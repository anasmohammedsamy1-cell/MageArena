package com.magearena.voice;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads the name of the missing library from a native load error message (used in logs and chat). Pure logic. */
public final class VoiceDiagnostics {
	/** Linux/glibc dlopen: "libsherpa-onnx-jni.so: libstdc++.so.6: cannot open shared object file: ...". */
	private static final Pattern DLOPEN_MISSING = Pattern.compile("([^\\s:]+): cannot open shared object file");
	/** macOS dyld: "Library not loaded: @rpath/libonnxruntime.dylib". */
	private static final Pattern MACHO_MISSING = Pattern.compile("Library not loaded: (\\S+)");

	private VoiceDiagnostics() {
	}

	/** First missing library named in the message, or empty when the message does not name one (for example Windows). */
	public static Optional<String> firstMissingLibrary(String message) {
		if (message == null) {
			return Optional.empty();
		}
		Matcher m = DLOPEN_MISSING.matcher(message);
		if (m.find()) {
			return Optional.of(m.group(1));
		}
		Matcher mach = MACHO_MISSING.matcher(message);
		if (mach.find()) {
			return Optional.of(mach.group(1));
		}
		return Optional.empty();
	}
}
