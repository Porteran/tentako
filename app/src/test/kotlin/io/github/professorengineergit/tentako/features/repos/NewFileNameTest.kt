package io.github.professorengineergit.tentako.features.repos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NewFileNameTest {
    @Test
    fun slashesMakeFolders() {
        assertEquals("docs/notes.md", NewFileName.clean(" docs / notes.md "))
        assertEquals("a/b/c.txt", NewFileName.clean("/a//b/c.txt"))
        assertTrue(NewFileName.valid("docs/notes.md"))
    }

    @Test
    fun aFolderAloneIsNotAFile() {
        assertFalse(NewFileName.valid("docs/"))
        assertFalse(NewFileName.valid("   "))
        assertFalse(NewFileName.valid("../secret"))
        assertFalse(NewFileName.valid(".git/config"))
    }
}
