package com.magearena.voice;

import java.nio.file.Path;

/** Paths of the extracted voice models and the libraries' support files. Pure data. */
public record VoiceModelFiles(Path silero, Path encoder, Path decoder, Path joiner, Path tokens, Path emptyKeywords) {
}
