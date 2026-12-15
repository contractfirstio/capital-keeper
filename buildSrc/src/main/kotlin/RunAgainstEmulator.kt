import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.JavaExec
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction
import java.io.File
import java.net.Socket
import java.util.concurrent.TimeUnit

abstract class WriteRuntimeClasspath : DefaultTask() {
    @get:InputFiles
    @get:Classpath
    abstract val runtimeClasspath: ConfigurableFileCollection

    @get:OutputFile
    abstract val destination: RegularFileProperty

    @TaskAction
    fun write() {
        destination.get().asFile.writeText(
            runtimeClasspath.files.joinToString(File.pathSeparator) { it.absolutePath },
        )
    }
}

abstract class RunAgainstEmulator : JavaExec() {
    @get:InputFile
    abstract val emulatorClasspathFile: RegularFileProperty

    @get:Input
    abstract val emulatorPort: Property<Int>

    @TaskAction
    override fun exec() {
        val java = File(System.getProperty("java.home"), "bin/java").absolutePath
        val port = emulatorPort.get()
        val emulator = ProcessBuilder(
            java,
            "-cp",
            emulatorClasspathFile.get().asFile.readText(),
            "capitalkeeper.ib.EmulatedGatewayServerKt",
            port.toString(),
        )
            .inheritIO()
            .start()
        try {
            awaitEmulator(emulator, port)
            super.exec()
        } finally {
            emulator.destroy()
            if (!emulator.waitFor(5, TimeUnit.SECONDS)) {
                emulator.destroyForcibly()
            }
        }
    }
}

fun awaitEmulator(process: Process, port: Int) {
    val deadline = System.currentTimeMillis() + 15_000
    var lastError: Exception? = null
    while (System.currentTimeMillis() < deadline) {
        if (!process.isAlive) {
            throw GradleException(
                "IB gateway emulator exited before listening on $port (code ${process.exitValue()})",
            )
        }
        try {
            Socket("127.0.0.1", port).close()
            return
        } catch (error: Exception) {
            lastError = error
            Thread.sleep(100)
        }
    }
    process.destroy()
    throw GradleException("IB gateway emulator did not listen on $port", lastError)
}
