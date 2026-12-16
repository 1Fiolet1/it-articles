package ru.seleznev.grpc

import io.grpc.Status
import kotlinx.coroutines.runBlocking
import org.springframework.http.HttpStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class RpcCallsTest {
    private val calls = RpcCalls(timeoutMs = 100, retryDelayMs = 0)

    @Test
    fun `read retries a temporary failure once`() =
        runBlocking {
            var attempts = 0
            val result =
                calls.call("catalog") { deadline ->
                    assertEquals(100L, deadline)
                    attempts++
                    if (attempts == 1) throw Status.UNAVAILABLE.asException()
                    "ok"
                }

            assertEquals("ok", result)
            assertEquals(2, attempts)
        }

    @Test
    fun `write with uncertain result is not retried`() =
        runBlocking {
            var attempts = 0
            val error =
                assertFailsWith<DownstreamFailure> {
                    calls.call("users", retryOnUnavailable = false) {
                        attempts++
                        throw Status.UNAVAILABLE.asException()
                    }
                }
            assertEquals(1, attempts)
            assertEquals(HttpStatus.SERVICE_UNAVAILABLE, error.httpStatus)
        }

    @Test
    fun `deadline maps to 504 without retry`() =
        runBlocking {
            var attempts = 0
            val error =
                assertFailsWith<DownstreamFailure> {
                    calls.call("catalog") {
                        attempts++
                        throw Status.DEADLINE_EXCEEDED.asException()
                    }
                }
            assertEquals(1, attempts)
            assertEquals(HttpStatus.GATEWAY_TIMEOUT, error.httpStatus)
        }
}
