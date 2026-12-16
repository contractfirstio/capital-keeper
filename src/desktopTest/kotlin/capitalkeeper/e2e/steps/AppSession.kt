package capitalkeeper.e2e.steps

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runSkikoComposeUiTest
import capitalkeeper.App
import capitalkeeper.GATEWAY_URL_PROPERTY
import capitalkeeper.ib.EmulatedGatewayServer
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

@OptIn(ExperimentalTestApi::class)
object AppSession {
    private val tasks = LinkedBlockingQueue<() -> Unit>()
    private val stopped = AtomicBoolean(true)
    private val test = AtomicReference<ComposeUiTest?>(null)
    private var worker: Thread? = null
    private var gateway: EmulatedGatewayServer? = null

    fun open() {
        check(worker == null) { "UI session is already open" }
        val server = EmulatedGatewayServer()
        server.start()
        gateway = server
        System.setProperty(GATEWAY_URL_PROPERTY, server.url)
        stopped.set(false)
        test.set(null)
        val ready = CountDownLatch(1)
        val startup = AtomicReference<Throwable?>(null)
        val thread = Thread {
            try {
                runSkikoComposeUiTest(size = Size(1680f, 1050f)) {
                    test.set(this)
                    setContent { App() }
                    waitForIdle()
                    ready.countDown()
                    while (!stopped.get()) {
                        val task = tasks.poll(20, TimeUnit.MILLISECONDS) ?: continue
                        task()
                    }
                }
            } catch (thrown: Throwable) {
                startup.set(thrown)
                ready.countDown()
            }
        }
        thread.name = "capital-keeper-ui-test"
        thread.isDaemon = true
        thread.start()
        worker = thread
        check(ready.await(20, TimeUnit.SECONDS)) { "UI session did not start" }
        startup.get()?.let { throw it }
    }

    fun use(block: ComposeUiTest.() -> Unit) {
        val current = test.get() ?: error("UI session is not open")
        val done = CountDownLatch(1)
        val failure = AtomicReference<Throwable?>(null)
        tasks.put {
            try {
                current.block()
            } catch (thrown: Throwable) {
                failure.set(thrown)
            } finally {
                done.countDown()
            }
        }
        check(done.await(20, TimeUnit.SECONDS)) { "UI session timed out" }
        failure.get()?.let { throw it }
    }

    fun close() {
        stopped.set(true)
        worker?.join(5_000)
        worker = null
        test.set(null)
        tasks.clear()
        System.clearProperty(GATEWAY_URL_PROPERTY)
        gateway?.stop()
        gateway = null
    }
}
