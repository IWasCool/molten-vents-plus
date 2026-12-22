package com.ourcreation.moltenventsplus.scanner;

import java.util.Objects;
import java.util.function.Consumer;

/** Client callbacks are installed by the client subscriber; this class is safe on a dedicated server. */
public final class ScannerClientHooks {
    private static Runnable open = () -> {};
    private static Runnable stop = () -> {};
    private static Consumer<ScannerNetwork.Result> result = value -> {};

    public static void setOpen(Runnable callback) { open = Objects.requireNonNull(callback); }
    public static void setResult(Consumer<ScannerNetwork.Result> callback) { result = Objects.requireNonNull(callback); }
    public static void setStop(Runnable callback) { stop = Objects.requireNonNull(callback); }
    public static void open() { open.run(); }
    public static void stop() { stop.run(); }
    static void accept(ScannerNetwork.Result value) { result.accept(value); }

    private ScannerClientHooks() {}
}
