package dev.ethan.notecard;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.zip.GZIPInputStream;

/**
 * Purr: NoteCard's own compression, built for a few hundred bytes of notes on an NFC card.
 *
 * Zip-style compression (deflate) learns as it goes, which barely gets started on something
 * as short as a card. Purr arrives already knowing how English and NoteCard notes tend to go:
 * it is primed with about 1.3 MB of public-domain books and a primer of note-shaped text in
 * the card's own format (checklists, tags, links, flags). It then predicts each next byte from
 * the four before it, blending what it saw after 4, 3, 2, 1 and 0 bytes of the same context
 * (Witten-Bell blending), and keeps learning from the note itself as it goes. A range coder
 * turns those predictions into bits: likely bytes cost a fraction of a bit, surprises cost more.
 *
 * Card-sized details:
 *  - The length goes first as a 1-2 byte number, so no end marker is needed.
 *  - The coder's final bytes are chosen to end in zeros, which are then left off the card:
 *    the decoder reads missing bytes as zeros.
 *  - Everything is integer arithmetic, so every phone computes exactly the same thing.
 *
 * THE PRIMER AND EVERY CONSTANT HERE ARE FROZEN. Cards saved with this version must open forever.
 * To change anything, add a new version next to this one; PurrTest checks the primer's hash.
 */
public final class Purr {
    /** Bytes of context used to predict the next byte. */
    static final int ORDER = 4;
    /** Weight of what's learned from the note being compressed, against the primer's counts. */
    private static final int LEARN = 4;
    /** How much each primer note counts, against the books. */
    private static final int NOTE_WEIGHT = 2;
    /** Fixed-point scale for blended probabilities (2^24 = certainty). */
    private static final int P_BITS = 24;
    private static final long P_ONE = 1L << P_BITS;
    /** The coder's frequencies add up to at most 2^16. */
    private static final int F_BITS = 16;
    private static final long TOP = 1L << 24;
    /** The longest text Purr handles (2 length bytes). */
    static final int MAX_LEN = 16383;

    private static volatile Purr shared;

    /** The shared model, built on first use from the primer bundled with the app. */
    public static Purr get() {
        Purr p = shared;
        if (p != null) return p;
        synchronized (Purr.class) {
            if (shared == null) {
                try (InputStream in = Purr.class.getResourceAsStream("/dev/ethan/notecard/purr.gz")) {
                    if (in == null) throw new IllegalStateException("purr.gz is missing");
                    shared = new Purr(readPrimer(in));
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
            }
            return shared;
        }
    }

    /** The unpacked primer, for checking its hash. */
    static byte[][] readPrimer(InputStream raw) throws IOException {
        DataInputStream in = new DataInputStream(new GZIPInputStream(raw));
        int books = in.readInt();
        int notes = in.readInt();
        byte[] a = new byte[books];
        byte[] b = new byte[notes];
        in.readFully(a);
        in.readFully(b);
        return new byte[][] { a, b };
    }

    // The primed model, packed after building: for each context, the bytes seen after it.
    private final long[] ctxKeys;   // open-addressing table: context key -> context number + 1
    private final int[] ctxNum;
    private final int[] ctxStart;   // where that context's bytes start in syms/counts
    private final int[] ctxLen;     // how many different bytes followed it
    private final int[] ctxTotal;   // how many times it was seen, weighted
    private final byte[] syms;
    private final int[] counts;

    Purr(byte[][] primer) {
        Counts t = new Counts(1 << 20);
        feed(t, primer[0], 1);
        feed(t, primer[1], NOTE_WEIGHT);
        // Pack: sort every (context, byte) pair so each context's bytes sit together.
        long[] all = new long[t.used];
        int m = 0;
        for (int i = 0; i < t.keys.length; i++) if (t.keys[i] != 0) all[m++] = t.keys[i] - 1;
        java.util.Arrays.sort(all);
        syms = new byte[m];
        counts = new int[m];
        int nctx = 0;
        for (int i = 0; i < m; i++) if (i == 0 || (all[i] >>> 8) != (all[i - 1] >>> 8)) nctx++;
        ctxStart = new int[nctx];
        ctxLen = new int[nctx];
        ctxTotal = new int[nctx];
        int cap = Integer.highestOneBit(Math.max(nctx, 2)) * 4;
        ctxKeys = new long[cap];
        ctxNum = new int[cap];
        int ci = -1;
        for (int i = 0; i < m; i++) {
            long e = all[i];
            if (i == 0 || (e >>> 8) != (all[i - 1] >>> 8)) {
                ci++;
                ctxStart[ci] = i;
                long key = (e >>> 8) + 1;
                int mask = cap - 1;
                int j = slot(key, mask);
                while (ctxKeys[j] != 0) j = (j + 1) & mask;
                ctxKeys[j] = key;
                ctxNum[j] = ci + 1;
            }
            int c = (int) (e & 0xFF);
            int v = t.get(e + 1);
            syms[i] = (byte) c;
            counts[i] = v;
            ctxLen[ci]++;
            ctxTotal[ci] += v;
        }
    }

    private static void feed(Counts t, byte[] data, int weight) {
        int hist = 0;
        int len = 0;
        for (byte by : data) {
            int c = by & 0xFF;
            for (int k = 0; k <= ORDER && k <= len; k++) t.add(symKey(k, ctx(hist, k), c), weight);
            hist = (hist << 8) | c;
            if (len < ORDER) len++;
        }
    }

    private static int ctx(int hist, int k) {
        return k == 0 ? 0 : k == 4 ? hist : hist & ((1 << (8 * k)) - 1);
    }

    /** Every (order, context, byte) fits exactly in a long, so there are no collisions. */
    private static long symKey(int k, int cx, int c) {
        return 1L + (((long) k) << 40) + ((cx & 0xFFFFFFFFL) << 8) + c;
    }

    /** The context part of a key: (order, context) without the byte. */
    private static long ctxKey(int k, int cx) {
        return 1L + (((long) k) << 32) + (cx & 0xFFFFFFFFL);
    }

    private static int slot(long key, int mask) {
        long h = key * 0x9E3779B97F4A7C15L;
        return (int) (h >>> 40) & mask;
    }

    /** The primed context's number, or -1 if the primer never saw it. */
    private int baseCtx(long key) {
        int mask = ctxKeys.length - 1;
        for (int j = slot(key, mask); ; j = (j + 1) & mask) {
            long kk = ctxKeys[j];
            if (kk == key) return ctxNum[j] - 1;
            if (kk == 0) return -1;
        }
    }

    /** Whether the primer saw byte c after context number ci (its bytes are sorted). */
    private boolean baseHas(int ci, int c) {
        int lo = ctxStart[ci], hi = lo + ctxLen[ci] - 1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            int v = syms[mid] & 0xFF;
            if (v == c) return true;
            if (v < c) lo = mid + 1; else hi = mid - 1;
        }
        return false;
    }

    // ------------------------------------------------------------------ public API

    public byte[] compress(byte[] in) {
        if (in.length > MAX_LEN) throw new IllegalArgumentException("too long for Purr");
        ByteArrayOutputStream out = new ByteArrayOutputStream(in.length / 2 + 8);
        writeLen(out, in.length);
        if (in.length == 0) return out.toByteArray();
        Coder rc = new Coder();
        Session s = new Session();
        int[] f = new int[256];
        for (byte by : in) {
            int c = by & 0xFF;
            int total = s.freqs(f);
            rc.encode(cum(f, c), f[c], total);
            s.learn(c);
        }
        byte[] tail = rc.finish();
        out.write(tail, 0, tail.length);
        return out.toByteArray();
    }

    public byte[] decompress(byte[] in) throws IOException {
        int[] pos = { 0 };
        int n = readLen(in, pos);
        byte[] outb = new byte[n];
        if (n == 0) return outb;
        Decoder rd = new Decoder(in, pos[0]);
        Session s = new Session();
        int[] f = new int[256];
        for (int i = 0; i < n; i++) {
            int total = s.freqs(f);
            int v = rd.peek(total);
            int c = 0;
            int lo = 0;
            while (c < 255 && lo + f[c] <= v) { lo += f[c]; c++; }
            rd.take(lo, f[c]);
            outb[i] = (byte) c;
            s.learn(c);
        }
        return outb;
    }

    private static int cum(int[] f, int c) {
        int s = 0;
        for (int i = 0; i < c; i++) s += f[i];
        return s;
    }

    private static void writeLen(ByteArrayOutputStream out, int n) {
        if (n < 0x80) out.write(n);
        else { out.write(0x80 | (n >>> 8)); out.write(n & 0xFF); }
    }

    private static int readLen(byte[] b, int[] pos) throws IOException {
        if (b.length < 1) throw new IOException("Purr data is empty");
        int a = b[pos[0]++] & 0xFF;
        if (a < 0x80) return a;
        if (b.length < 2) throw new IOException("Purr data is too short");
        return ((a & 0x7F) << 8) | (b[pos[0]++] & 0xFF);
    }

    // ------------------------------------------------------------------ the model

    /** What one text teaches about one context: the bytes that followed it here. */
    private static final class Seen {
        int total;      // times seen in this text
        int newBytes;   // bytes the primer never saw after this context
        int size;
        int[] sym = new int[4];
        int[] cnt = new int[4];

        void add(int c, boolean primerKnows) {
            total++;
            for (int i = 0; i < size; i++) if (sym[i] == c) { cnt[i]++; return; }
            if (size == sym.length) {
                sym = java.util.Arrays.copyOf(sym, size * 2);
                cnt = java.util.Arrays.copyOf(cnt, size * 2);
            }
            sym[size] = c;
            cnt[size] = 1;
            size++;
            if (!primerKnows) newBytes++;
        }
    }

    /**
     * One compression or decompression: the primer's counts plus what this text teaches.
     *
     * For each order k from 0 to 4 (when there are k bytes of history), with n = times the
     * context was seen (primer + LEARN x this text) and u = different bytes seen after it:
     *     p[c] = p[c] * u / (n + u)                      for every byte, then
     *     p[c] += count(c) * 2^24 / (n + u)             for each byte seen after the context.
     * Starting from p = 2^24 / 256 each. Frequencies are then f[c] = 1 + p[c] * (2^16 - 256) / 2^24.
     */
    private final class Session {
        private final java.util.HashMap<Long, Seen> mine = new java.util.HashMap<>();
        private final long[] p = new long[256];
        private final long[] keys = new long[ORDER + 1];
        private final int[] base = new int[ORDER + 1];
        private int hist = 0x1E;   // as if right after a note separator
        private int len = 1;

        /** Fills f[0..255] with the coder's frequencies for the next byte; returns their total (at most 2^16). */
        int freqs(int[] f) {
            java.util.Arrays.fill(p, P_ONE / 256);
            for (int k = 0; k <= ORDER; k++) {
                if (k > len) { base[k] = -1; keys[k] = 0; continue; }
                long key = ctxKey(k, ctx(hist, k));
                keys[k] = key;
                int bi = baseCtx(key);
                base[k] = bi;
                Seen m = mine.get(key);
                long n = (bi >= 0 ? ctxTotal[bi] : 0) + (m != null ? (long) LEARN * m.total : 0);
                if (n == 0) continue;
                long u = (bi >= 0 ? ctxLen[bi] : 0) + (m != null ? m.newBytes : 0);
                long d = n + u;
                for (int c = 0; c < 256; c++) p[c] = p[c] * u / d;
                if (bi >= 0) {
                    int end = ctxStart[bi] + ctxLen[bi];
                    for (int j = ctxStart[bi]; j < end; j++) p[syms[j] & 0xFF] += counts[j] * P_ONE / d;
                }
                if (m != null) {
                    for (int j = 0; j < m.size; j++) p[m.sym[j]] += (long) LEARN * m.cnt[j] * P_ONE / d;
                }
            }
            int total = 0;
            long room = (1L << F_BITS) - 256;
            for (int c = 0; c < 256; c++) {
                int fc = 1 + (int) ((p[c] * room) >>> P_BITS);
                f[c] = fc;
                total += fc;
            }
            return total;
        }

        /** Learns that byte c came next (call after freqs, which looked up this position's contexts). */
        void learn(int c) {
            for (int k = 0; k <= ORDER && k <= len; k++) {
                Seen m = mine.get(keys[k]);
                if (m == null) { m = new Seen(); mine.put(keys[k], m); }
                int bi = base[k];
                m.add(c, bi >= 0 && baseHas(bi, c));
            }
            hist = (hist << 8) | c;
            if (len < ORDER) len++;
        }
    }

    /** A growable open-addressing table of counts, only used while building the model. */
    private static final class Counts {
        long[] keys;
        int[] vals;
        int used;

        Counts(int cap) {
            keys = new long[cap];
            vals = new int[cap];
        }

        int get(long key) {
            int mask = keys.length - 1;
            for (int i = slot(key, mask); ; i = (i + 1) & mask) {
                long kk = keys[i];
                if (kk == key) return vals[i];
                if (kk == 0) return 0;
            }
        }

        void add(long key, int w) {
            int mask = keys.length - 1;
            int i = slot(key, mask);
            while (keys[i] != 0 && keys[i] != key) i = (i + 1) & mask;
            if (keys[i] == 0) { keys[i] = key; used++; }
            vals[i] += w;
            if (used * 2 > keys.length) grow();
        }

        private void grow() {
            long[] ok = keys; int[] ov = vals;
            keys = new long[ok.length * 2];
            vals = new int[ok.length * 2];
            int mask = keys.length - 1;
            for (int i = 0; i < ok.length; i++) {
                if (ok[i] == 0) continue;
                int j = slot(ok[i], mask);
                while (keys[j] != 0) j = (j + 1) & mask;
                keys[j] = ok[i];
                vals[j] = ov[i];
            }
        }
    }

    // ------------------------------------------------------------------ the range coder

    /** A 32-bit range coder with carry handling (the same scheme as LZMA's). */
    private static final class Coder {
        private long low = 0;
        private long range = 0xFFFFFFFFL;
        private int cache = 0;
        private long cacheSize = 1;
        private boolean first = true;
        private final ByteArrayOutputStream out = new ByteArrayOutputStream();

        void encode(int cum, int freq, int total) {
            long r = range / total;
            low += r * cum;
            range = r * freq;
            while (range < TOP) {
                range <<= 8;
                shiftLow();
            }
        }

        private void shiftLow() {
            if (low < 0xFF000000L || low > 0xFFFFFFFFL) {
                int carry = (int) (low >>> 32);
                int temp = cache;
                do {
                    emit((temp + carry) & 0xFF);
                    temp = 0xFF;
                } while (--cacheSize != 0);
                cache = (int) ((low >>> 24) & 0xFF);
            }
            cacheSize++;
            low = (low & 0x00FFFFFFL) << 8;
        }

        private void emit(int b) {
            // The very first byte is always zero, so it never goes on the card.
            if (first) { first = false; return; }
            out.write(b);
        }

        /** Picks the final value with the most trailing zero bytes, then drops those zeros. */
        byte[] finish() {
            for (int z = 4; z >= 0; z--) {
                long mask = (1L << (8 * z)) - 1;
                long v = (low + mask) & ~mask;
                if (v <= low + range - 1) { low = v; break; }
            }
            for (int i = 0; i < 5; i++) shiftLow();
            byte[] b = out.toByteArray();
            int n = b.length;
            while (n > 0 && b[n - 1] == 0) n--;
            return java.util.Arrays.copyOf(b, n);
        }
    }

    private static final class Decoder {
        private final byte[] in;
        private int pos;
        private long range = 0xFFFFFFFFL;
        private long code = 0;
        private long r;

        Decoder(byte[] in, int start) {
            this.in = in;
            this.pos = start;
            for (int i = 0; i < 4; i++) code = (code << 8) | next();
        }

        private int next() {
            // Past the end, the card's dropped zeros come back as zeros.
            return pos < in.length ? (in[pos++] & 0xFF) : 0;
        }

        /** Where the code falls, in the same units as the frequencies. */
        int peek(int total) {
            r = range / total;
            long v = code / r;
            return (int) Math.min(v, total - 1);
        }

        void take(int cum, int freq) {
            code -= r * cum;
            range = r * freq;
            while (range < TOP) {
                code = ((code << 8) | next()) & 0xFFFFFFFFL;
                range <<= 8;
            }
        }
    }
}
