package icyllis.modernui.mc;

import org.apache.logging.log4j.Marker;
import org.apache.logging.log4j.MarkerManager;
import org.lwjgl.PointerBuffer;
import org.lwjgl.util.tinyfd.TinyFileDialogs;
import org.lwjgl.system.MemoryStack;

import javax.annotation.Nullable;
import java.io.IOException;
import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * MC 26.2 still ships GLFW and tinyfd, so the native dialogs use the same API and
 * the same signatures as the 26.3 SDL3 implementation.
 * <p>
 * On Linux the bundled {@code liblwjgl_tinyfd} can crash the whole process (SIGSEGV)
 * when no dialog backend such as zenity or kdialog is reachable; that crash cannot be
 * caught from Java. Linux therefore goes through zenity/kdialog directly and only
 * falls back to tinyfd on the other platforms.
 */
public final class FileDialogs {

    private static final Marker MARKER = MarkerManager.getMarker("FileDialog");

    private static final boolean IS_LINUX =
            System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("linux");

    private FileDialogs() {
    }

    @Nullable
    public static String openFileDialog(@Nullable String title, @Nullable String description,
                                        String... extensions) {
        if (IS_LINUX) {
            return linuxDialog(false, title, description, null, extensions);
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer filters = filters(stack, extensions);
            if (filters == null) {
                return null;
            }
            return TinyFileDialogs.tinyfd_openFileDialog(title, null, filters, description, false);
        } catch (Throwable t) {
            ModernUIMod.LOGGER.warn(MARKER, "Failed to show the native open dialog", t);
            return null;
        }
    }

    @Nullable
    public static String saveFileDialog(@Nullable String defaultFileName, @Nullable String description,
                                        String... extensions) {
        if (IS_LINUX) {
            return linuxDialog(true, null, description, defaultFileName, extensions);
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer filters = filters(stack, extensions);
            if (filters == null) {
                return null;
            }
            return TinyFileDialogs.tinyfd_saveFileDialog(null, defaultFileName, filters, description);
        } catch (Throwable t) {
            ModernUIMod.LOGGER.warn(MARKER, "Failed to show the native save dialog", t);
            return null;
        }
    }

    @Nullable
    private static PointerBuffer filters(MemoryStack stack, @Nullable String[] extensions) {
        if (extensions == null || extensions.length == 0) {
            return null;
        }
        PointerBuffer filters = stack.mallocPointer(extensions.length);
        for (String extension : extensions) {
            filters.put(stack.nUTF8("*." + extension, true));
        }
        filters.rewind();
        return filters;
    }

    @Nullable
    private static String linuxDialog(boolean save, @Nullable String title,
                                      @Nullable String description, @Nullable String defaultName,
                                      String... extensions) {
        String filterName = description != null ? description : "*";
        StringBuilder globs = new StringBuilder();
        if (extensions != null) {
            for (String extension : extensions) {
                if (globs.length() > 0) {
                    globs.append(' ');
                }
                globs.append("*.").append(extension);
            }
        }
        if (globs.length() == 0) {
            globs.append('*');
        }
        String heading = title != null ? title : (save ? "Save File" : "Open File");

        // zenity: widely available on GTK desktops (GNOME, XFCE, Cinnamon, ...).
        List<String> zenity = new ArrayList<>();
        zenity.add("zenity");
        zenity.add("--file-selection");
        zenity.add("--title=" + heading);
        if (save) {
            zenity.add("--save");
            zenity.add("--confirm-overwrite");
            if (defaultName != null && !defaultName.isEmpty()) {
                zenity.add("--filename=" + defaultName);
            }
        }
        zenity.add("--file-filter=" + filterName + " | " + globs);
        String path = runAndReadLine(zenity);
        if (path != null) {
            return path;
        }

        // kdialog: KDE desktops.
        List<String> kdialog = new ArrayList<>();
        kdialog.add("kdialog");
        kdialog.add(save ? "--getsavefilename" : "--getopenfilename");
        kdialog.add(".");
        kdialog.add(filterName + " (" + globs + ")");
        if (save && defaultName != null && !defaultName.isEmpty()) {
            kdialog.add("--title");
            kdialog.add(heading);
        }
        return runAndReadLine(kdialog);
    }

    /**
     * Runs the command, returning its first non-empty stdout line, or null when the tool
     * is missing, the user cancels (non-zero exit) or the output is empty.
     */
    @Nullable
    private static String runAndReadLine(List<String> command) {
        Process process = null;
        try {
            process = new ProcessBuilder(command)
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start();
            String output = readAll(process.getInputStream());
            int exit = process.waitFor();
            if (exit != 0) {
                // Non-zero also covers "user cancelled"; only report when nothing was chosen.
                return null;
            }
            String line = output.strip();
            if (line.isEmpty()) {
                return null;
            }
            int newline = line.indexOf('\n');
            if (newline >= 0) {
                line = line.substring(0, newline).strip();
            }
            return line.isEmpty() ? null : line;
        } catch (IOException e) {
            // The tool is not installed; try the next backend.
            return null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        } finally {
            if (process != null) {
                process.destroy();
            }
        }
    }

    private static String readAll(InputStream in) throws IOException {
        var out = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int read;
        while ((read = in.read(buffer)) != -1) {
            out.write(buffer, 0, read);
        }
        return out.toString(StandardCharsets.UTF_8);
    }
}
