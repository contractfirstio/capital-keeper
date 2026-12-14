import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import capitalkeeper.App

fun main() = application {
    Window(onCloseRequest = ::exitApplication, title = "Capital Keeper") {
        App()
    }
}
