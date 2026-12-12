package app.template.extension;
public final class ExperimentalWebNative {
 static { System.loadLibrary("webredirect"); }
 public static native int start(java.io.FileDescriptor control);
}
