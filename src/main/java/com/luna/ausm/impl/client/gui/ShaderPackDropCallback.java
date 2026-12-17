package com.luna.ausm.impl.client.gui;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWDropCallback;
import org.lwjgl.opengl.Display;

/** Isolates optional GLFW classes from the shader screen on LWJGL 2 runtimes. */
final class ShaderPackDropCallback {
    private final long window;
    private final GLFWDropCallback callback;
    private final GLFWDropCallback previous;

    private ShaderPackDropCallback(long window, GLFWDropCallback callback, GLFWDropCallback previous) {
        this.window = window;
        this.callback = callback;
        this.previous = previous;
    }

    static ShaderPackDropCallback install(Consumer<List<Path>> handler) {
        long window = Display.getWindow();
        if (window == 0L) return null;
        GLFWDropCallback callback = GLFWDropCallback.create((ignored, count, names) -> {
            List<Path> paths = new ArrayList<>();
            for (int i = 0; i < count; i++) {
                String name = GLFWDropCallback.getName(names, i);
                if (name != null && !name.isBlank()) paths.add(Paths.get(name));
            }
            handler.accept(paths);
        });
        return new ShaderPackDropCallback(window, callback, GLFW.glfwSetDropCallback(window, callback));
    }

    void close() {
        if (Display.getWindow() == window) GLFW.glfwSetDropCallback(window, previous);
        callback.free();
    }
}
