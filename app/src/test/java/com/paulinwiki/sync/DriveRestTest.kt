package com.paulinwiki.sync

import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test

class DriveRestTest {
    private lateinit var server: MockWebServer
    private lateinit var drive: DriveRest

    @Before fun setUp() {
        server = MockWebServer(); server.start()
        drive = DriveRest(token = { "tok" }, base = server.url("/").toString().trimEnd('/'))
    }
    @After fun tearDown() = server.close()

    private fun json(body: String, code: Int = 200) =
        server.enqueue(MockResponse.Builder().code(code).addHeader("Content-Type", "application/json").body(body).build())

    @Test fun criaAsPastasQuandoNaoExistem() = runBlocking {
        json("""{"files":[]}""")
        json("""{"id":"root1"}""")
        json("""{"files":[{"id":"img1","name":"images"}]}""")
        assertEquals("root1" to "img1", drive.ensureFolders())
        val list = server.takeRequest()
        assertEquals("Bearer tok", list.headers["Authorization"])
        assertTrue(list.url.queryParameter("q")!!.contains("name='PaulinWiki'"))
        val create = server.takeRequest()
        assertEquals("POST", create.method)
        assertTrue(create.body!!.utf8().contains("application/vnd.google-apps.folder"))
        assertTrue(server.takeRequest().url.queryParameter("q")!!.contains("'root1' in parents"))
    }

    @Test fun listaComPaginacao() = runBlocking {
        json("""{"files":[{"id":"1","name":"a.jpg"}],"nextPageToken":"p2"}""")
        json("""{"files":[{"id":"2","name":"b.jpg"}]}""")
        assertEquals(mapOf("a.jpg" to "1", "b.jpg" to "2"), drive.listImages("imgs"))
        server.takeRequest()
        assertEquals("p2", server.takeRequest().url.queryParameter("pageToken"))
    }

    @Test fun atualizaODataJsonExistente() = runBlocking {
        json("""{"files":[{"id":"d1","name":"data.json","version":"7"}]}""")
        assertEquals(DriveFile("d1", "7"), drive.findData("root"))
        json("""{"id":"d1","version":"8"}""")
        assertEquals(DriveFile("d1", "8"), drive.uploadData("root", "d1", "{}"))
        server.takeRequest()
        val patch = server.takeRequest()
        assertEquals("PATCH", patch.method)
        assertTrue(patch.url.encodedPath.endsWith("/upload/drive/v3/files/d1"))
    }

    @Test fun semDataJson() = runBlocking {
        json("""{"files":[]}""")
        assertNull(drive.findData("root"))
    }

    @Test fun erroDoDriveViraMensagemClara() = runBlocking {
        json("""{"error":{"code":403,"errors":[{"reason":"accessNotConfigured"}]}}""", code = 403)
        try { drive.downloadText("x"); fail() } catch (e: java.io.IOException) { assertTrue(e.message!!.contains("Google Drive API")) }
    }

    @Test fun loginVencido() = runBlocking {
        json("{}", code = 401)
        try { drive.downloadText("x"); fail() } catch (e: DriveAuthException) { }
    }
}
