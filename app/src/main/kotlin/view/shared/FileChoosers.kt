package view.shared

import java.awt.FileDialog
import java.awt.Font
import java.awt.Frame
import java.awt.GraphicsEnvironment
import java.io.File
import java.io.FilenameFilter
import javax.swing.JFileChooser
import javax.swing.UIManager
import javax.swing.filechooser.FileNameExtensionFilter
import javax.swing.plaf.FontUIResource
import javax.swing.plaf.synth.Region

/**
 * File/folder pickers that avoid the native GTK dialog on Linux.
 *
 * On Linux, `java.awt.FileDialog` opens a native GTK dialog inside the app process, and GTK's sub-pixel (LCD) text
 * rendering fails there ("Gtk-WARNING: drawing failure for widget ...: error occurred in libfreetype"), leaving the
 * dialog without text. JFileChooser draws its text with Java2D, which Main.kt switches to grayscale antialiasing on
 * Linux (it keeps the GTK look-and-feel), so it is used there; macOS and Windows keep the native dialog.
 */
object FileChoosers {

    private val os = System.getProperty("os.name").lowercase()
    private val isMac = os.contains("mac")
    private val isLinux = !isMac && !os.contains("win")

    init {
        if (isLinux) fixGtkFontScale()
    }

    /**
     * On HiDPI Linux the GTK look-and-feel computes font sizes from GTK's DPI (already scaled), and Java2D then applies
     * `sun.java2d.uiScale` (set by Skiko) on top, so Swing text comes out twice as large. Divide the GTK fonts by the
     * UI scale. GTKStyle reads `<Region>.font` from UIManager before its own font, so overriding those keys is enough.
     */
    private fun fixGtkFontScale() {
        if (!UIManager.getLookAndFeel().javaClass.name.contains("GTKLookAndFeel")) return
        val scale = runCatching {
            GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice.defaultConfiguration.defaultTransform.scaleX
        }.getOrDefault(1.0)
        if (scale <= 1.0) return

        val keys = UIManager.getLookAndFeelDefaults().keys.mapNotNull { it as? String }.filter { it.endsWith(".font") } +
            Region::class.java.fields
                .filter { it.type == Region::class.java }
                .mapNotNull { (it.get(null) as? Region)?.name?.let { name -> "$name.font" } }
        val fallback = UIManager.getFont("Label.font")
        for (key in keys.toSet()) {
            val font: Font = UIManager.getFont(key) ?: fallback ?: continue
            UIManager.put(key, FontUIResource(font.deriveFont((font.size2D / scale).toFloat())))
        }
    }

    /**
     * Lets the user pick a file to open, limited to [extensions] (without dots).
     * [filterDescription] labels the filter in the Swing chooser (defaults to the extension patterns).
     */
    fun chooseOpenFile(title: String, extensions: List<String>, filterDescription: String? = null): File? {
        val lowered = extensions.map { it.lowercase() }
        if (isLinux) {
            val chooser = JFileChooser().apply {
                dialogTitle = title
                isAcceptAllFileFilterUsed = false
                fileFilter = FileNameExtensionFilter(
                    filterDescription ?: lowered.joinToString(", ") { "*.$it" },
                    *lowered.toTypedArray()
                )
            }
            return if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) chooser.selectedFile else null
        }
        val dialog = FileDialog(null as Frame?, title, FileDialog.LOAD)
        dialog.filenameFilter = FilenameFilter { _, name -> lowered.any { name.lowercase().endsWith(".$it") } }
        dialog.isVisible = true
        val dir = dialog.directory
        val name = dialog.file
        dialog.dispose()
        return if (dir != null && name != null) File(dir, name) else null
    }

    /**
     * Lets the user pick a file to save (the file may not exist yet). Adds [extension] when missing.
     * [initial] may be a full path or just a suggested file name.
     */
    fun chooseSaveFile(title: String, initial: File?, extension: String): File? {
        val initialDir = initial?.parentFile?.takeIf { it.isDirectory }
        val selected = if (isLinux) {
            val chooser = JFileChooser().apply {
                dialogTitle = title
                fileFilter = FileNameExtensionFilter("*.$extension", extension)
                initialDir?.let { currentDirectory = it }
                initial?.let { selectedFile = File(currentDirectory, it.name) }
            }
            if (chooser.showSaveDialog(null) == JFileChooser.APPROVE_OPTION) chooser.selectedFile else null
        } else {
            val dialog = FileDialog(null as Frame?, title, FileDialog.SAVE)
            initialDir?.let { dialog.directory = it.absolutePath }
            initial?.let { dialog.file = it.name }
            dialog.filenameFilter = FilenameFilter { _, name -> name.lowercase().endsWith(".$extension") }
            dialog.isVisible = true
            val dir = dialog.directory
            val name = dialog.file
            dialog.dispose()
            if (dir != null && name != null) File(dir, name) else null
        }
        return selected?.let {
            if (it.name.lowercase().endsWith(".$extension")) it else File(it.parentFile, "${it.name}.$extension")
        }
    }

    /** Lets the user pick an existing folder. */
    fun chooseDirectory(title: String, initial: File?): File? {
        if (isMac) {
            // The native macOS dialog only selects folders with this property set.
            System.setProperty("apple.awt.fileDialogForDirectories", "true")
            try {
                val dialog = FileDialog(null as Frame?, title, FileDialog.LOAD)
                initial?.takeIf { it.isDirectory }?.let { dialog.directory = it.absolutePath }
                dialog.isVisible = true
                val dir = dialog.directory
                val name = dialog.file
                dialog.dispose()
                return if (dir != null && name != null) File(dir, name) else null
            } finally {
                System.setProperty("apple.awt.fileDialogForDirectories", "false")
            }
        }
        val chooser = JFileChooser().apply {
            dialogTitle = title
            fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
            isAcceptAllFileFilterUsed = false
            initial?.takeIf { it.isDirectory }?.let { currentDirectory = it }
        }
        return if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) chooser.selectedFile else null
    }
}
