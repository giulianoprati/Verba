package it.intesys.audiototext

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareIntentsTest {
    private val pkg = "it.intesys.audiototext"

    @Test
    fun content_uri_from_another_app_is_accepted() {
        assertTrue(isAcceptableShareUri("content", "com.whatsapp.provider.media", pkg))
    }

    @Test
    fun file_uri_is_rejected() {
        assertFalse(isAcceptableShareUri("file", null, pkg))
    }

    @Test
    fun our_own_file_provider_is_rejected() {
        assertFalse(isAcceptableShareUri("content", "it.intesys.audiototext.logs", pkg))
    }

    @Test
    fun missing_scheme_is_rejected() {
        assertFalse(isAcceptableShareUri(null, null, pkg))
    }
}
