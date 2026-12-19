package com.stellarclient.music;

import java.nio.file.Path;

/**
 * One audio file in the music folder.
 *
 * @param playlist the subfolder it sits in ("" for files directly in the music folder)
 * @param title the file name without its ending, as shown on screen
 */
public record Track(Path file, String playlist, String title) {
}
