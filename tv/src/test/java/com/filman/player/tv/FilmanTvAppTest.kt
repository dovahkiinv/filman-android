package com.filman.player.tv

import android.content.Context
import coil3.PlatformContext
import okhttp3.OkHttpClient
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

class FilmanTvAppTest {

    @Test
    fun testImageLoaderCreation() {
        val app = FilmanTvApp()
        app.okHttpClient = mock(OkHttpClient::class.java)

        val context = mock(Context::class.java)
        `when`(context.applicationContext).thenReturn(context)

        val imageLoader = app.newImageLoader(context as PlatformContext)
        assertNotNull(imageLoader)
    }
}
