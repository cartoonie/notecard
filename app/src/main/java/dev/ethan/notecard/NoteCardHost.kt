package dev.ethan.notecard

import android.app.Activity

/**
 * Set by NoteCard Home when it shows NoteCard's own screens on its NoteCard page. In the NoteCard
 * app itself it's always null, and everything works as it always has.
 *
 * A few things only the NoteCard app can do: friends (your identity key lives in NoteCard's
 * keystore, which no other app can read) and backups. When NoteCard runs inside the launcher,
 * those hand over to the NoteCard app through these hooks.
 */
object NoteCardHost {
    interface Hooks {
        /** Open friends in the NoteCard app. */
        fun friends(a: Activity)
        /** Back up the open card from the NoteCard app. */
        fun backup(a: Activity)
    }

    @JvmStatic var hooks: Hooks? = null
}
