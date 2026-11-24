package com.paulinwiki

import com.paulinwiki.covers.OkHttpFetcher
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test

class ImageLoaderUserAgentTest {
    @Test fun imageRequestsIdentifyTheApp() {
        var ua: String? = null
        val client = imageHttpClient().newBuilder().addInterceptor { chain ->
            ua = chain.request().header("User-Agent")
            Response.Builder().request(chain.request()).protocol(Protocol.HTTP_1_1).code(200).message("OK")
                .body(ByteArray(0).toResponseBody()).build()
        }.build()
        client.newCall(Request.Builder().url("https://upload.wikimedia.org/x.jpg").build()).execute().close()
        assertEquals(OkHttpFetcher.USER_AGENT, ua)
    }
}
