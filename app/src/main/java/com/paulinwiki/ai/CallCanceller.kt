package com.paulinwiki.ai

import com.anthropic.backends.AnthropicBackend
import com.anthropic.client.okhttp.OkHttpClient
import com.anthropic.core.RequestOptions
import com.anthropic.core.http.HttpClient
import com.anthropic.core.http.HttpRequest
import com.anthropic.core.http.HttpResponse
import com.anthropic.core.http.Interceptor
import java.io.IOException
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutionException

/**
 * Permite cancelar de verdade a chamada à API que está em andamento.
 *
 * O SDK da Anthropic não repassa o cancelamento (nem da coroutine nem do `CompletableFuture`)
 * para a conexão do OkHttp. Este interceptor troca o transporte por um próprio, que faz cada
 * pedido com `executeAsync` e guarda o future: cancelar esse future cancela a `okhttp3.Call` e
 * fecha a conexão. A autenticação, as novas tentativas e a URL base continuam com o SDK, que
 * ficam em volta do transporte.
 *
 * Um por chamada: depois de [cancel], todo pedido novo falha na hora.
 */
class CallCanceller(apiKey: String) : Interceptor {
    // O transporte do SDK põe a chave no pedido (x-api-key) a partir do backend.
    private val transport: () -> HttpClient = {
        OkHttpClient.builder().backend(AnthropicBackend.builder().apiKey(apiKey).build()).build()
    }

    private val inFlight: MutableSet<CompletableFuture<HttpResponse>> = ConcurrentHashMap.newKeySet()

    @Volatile var isCancelled = false
        private set

    fun cancel() {
        isCancelled = true
        inFlight.forEach { it.cancel(true) }
    }

    override fun intercept(httpClient: HttpClient): HttpClient = Cancellable(transport(), sdkChain = httpClient)

    private inner class Cancellable(private val delegate: HttpClient, private val sdkChain: HttpClient) : HttpClient {
        override fun execute(request: HttpRequest, requestOptions: RequestOptions): HttpResponse {
            val future = executeAsync(request, requestOptions)
            return try {
                future.get()
            } catch (e: ExecutionException) {
                throw e.cause ?: e
            } catch (e: java.util.concurrent.CancellationException) {
                throw IOException("Chamada cancelada", e)
            } catch (e: InterruptedException) {
                future.cancel(true)
                Thread.currentThread().interrupt()
                throw IOException("Chamada interrompida", e)
            }
        }

        override fun executeAsync(request: HttpRequest, requestOptions: RequestOptions): CompletableFuture<HttpResponse> {
            if (isCancelled) return CompletableFuture<HttpResponse>().apply { completeExceptionally(IOException("Chamada cancelada")) }
            val future = delegate.executeAsync(request, requestOptions)
            inFlight += future
            future.whenComplete { _, _ -> inFlight -= future }
            // Um cancel() pode ter chegado entre a checagem acima e o registro.
            if (isCancelled) future.cancel(true)
            return future
        }

        override fun close() {
            delegate.close()
            sdkChain.close()
        }
    }
}
