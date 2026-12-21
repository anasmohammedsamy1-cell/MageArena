package com.magearena.voice;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

class VoiceDiagnosticsTest {

	@Test
	void namesTheFirstMissingLibraryOnLinux() {
		String msg = "/tmp/x/libsherpa-onnx-jni.so: libstdc++.so.6: cannot open shared object file: No such file or directory";
		assertEquals(Optional.of("libstdc++.so.6"), VoiceDiagnostics.firstMissingLibrary(msg));
	}

	@Test
	void namesTheMissingLibraryOnMacOs() {
		assertEquals(Optional.of("@rpath/libonnxruntime.dylib"),
				VoiceDiagnostics.firstMissingLibrary("dlopen: Library not loaded: @rpath/libonnxruntime.dylib"));
	}

	@Test
	void unknownMessagesNameNothing() {
		assertEquals(Optional.empty(), VoiceDiagnostics.firstMissingLibrary("The specified module could not be found"));
		assertEquals(Optional.empty(), VoiceDiagnostics.firstMissingLibrary(null));
	}
}
