package com.luna.ausm.impl.pipeline.shader;

import com.luna.ausm.api.pipeline.shader.RenderPass;
import com.luna.ausm.api.pipeline.shader.ShaderProgramSource;
import com.luna.ausm.impl.MainMod;
import com.luna.ausm.impl.pipeline.pack.ShaderEnvironmentDefines;
import com.luna.ausm.impl.pipeline.pack.ShaderProperties;
import com.luna.ausm.impl.pipeline.pack.ShaderPackDirectives;
import com.luna.ausm.impl.util.MinecraftReflectionCompat;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.TreeMap;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL41;
import org.lwjgl.opengl.GLContext;

/** Optional driver-specific cache. Invalid binaries always fall back to source compilation. */
public final class ShaderProgramBinaryCache {
    private static final int MAGIC = 0x41555331;
    private static final int MAX_BYTES = 64 * 1024 * 1024;
    private static final ThreadLocal<Boolean> WRITING = ThreadLocal.withInitial(() -> false);
    private static String jarDigest;
    private static boolean jarDigestChecked;
    private static String modVersions;
    private ShaderProgramBinaryCache() {}

    public static boolean isWriting() { return WRITING.get(); }
    public static void setWriting(boolean value) { if (value) WRITING.set(true); else WRITING.remove(); }

    public static String key(String packKey, RenderPass pass, ShaderProgramSource source, ShaderProperties properties,
                             ShaderPackDirectives directives) {
        try {
            if (!GLContext.getCapabilities().OpenGL41 || GL11.glGetInteger(GL41.GL_NUM_PROGRAM_BINARY_FORMATS) <= 0) return null;
            String version = jarDigest();
            if (version == null) return null;
            String material = "ausm-program-v1\n" + version + '\n' + packKey + '\n' + pass.name() + '\n'
                    + source.programId() + '\n' + source.name() + '\n'
                    + source.vertexPath() + '\n' + source.vertexSource() + '\n'
                    + source.tessellationControlPath() + '\n' + source.tessellationControlSource() + '\n'
                    + source.tessellationEvaluationPath() + '\n' + source.tessellationEvaluationSource() + '\n'
                    + source.geometryPath() + '\n' + source.geometrySource() + '\n'
                    + source.fragmentPath() + '\n' + source.fragmentSource() + '\n'
                    + new TreeMap<>(ShaderEnvironmentDefines.defineMap(properties.options())) + '\n'
                    + directives.capabilities() + '\n' + modVersions() + '\n'
                    + System.getProperty("ausm.dh.shaded", "true") + '\n'
                    + GL11.glGetString(GL11.GL_VENDOR) + '\n' + GL11.glGetString(GL11.GL_RENDERER) + '\n'
                    + GL11.glGetString(GL11.GL_VERSION) + '\n' + GL11.glGetString(GL20.GL_SHADING_LANGUAGE_VERSION);
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(material.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception | LinkageError failure) {
            MainMod.LOGGER.debug("[ShaderPrecompile] Program binary caching unavailable", failure);
            return null;
        }
    }

    public static ShaderProgram load(String key, String name, ShaderProgramSource source) {
        if (key == null) return null;
        Path path = cachePath(key);
        if (!Files.isRegularFile(path)) return null;
        int program = 0;
        try (DataInputStream in = new DataInputStream(Files.newInputStream(path))) {
            if (in.readInt() != MAGIC) throw new IOException("invalid header");
            int format = in.readInt();
            int length = in.readInt();
            if (length <= 0 || length > MAX_BYTES || length != Files.size(path) - 12) throw new IOException("invalid length");
            byte[] data = in.readNBytes(length);
            if (data.length != length) throw new IOException("truncated binary");
            ByteBuffer bytes = BufferUtils.createByteBuffer(length); bytes.put(data).flip();
            program = GL20.glCreateProgram();
            GL41.glProgramBinary(program, format, bytes);
            if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) != GL11.GL_TRUE) throw new IOException("driver rejected binary");
            ShaderProgram result = new ShaderProgram(name, program);
            result.setTessellated(source.tessellationControlPath() != null || source.tessellationControlSource() != null
                    || source.tessellationEvaluationPath() != null || source.tessellationEvaluationSource() != null);
            result.setGeometric(source.geometryPath() != null || source.geometrySource() != null);
            try { Files.setLastModifiedTime(path, java.nio.file.attribute.FileTime.fromMillis(System.currentTimeMillis())); }
            catch (IOException ignored) { }
            return result;
        } catch (IOException | RuntimeException | LinkageError failure) {
            if (program != 0) GL20.glDeleteProgram(program);
            try { Files.deleteIfExists(path); } catch (IOException ignored) { }
            MainMod.LOGGER.debug("[ShaderPrecompile] Cached program {} rejected; compiling from source", name, failure);
            return null;
        }
    }

    public static void save(String key, ShaderProgram program) {
        if (key == null) return;
        Path temporary = null;
        try {
            int size = GL20.glGetProgrami(program.getId(), GL41.GL_PROGRAM_BINARY_LENGTH);
            if (size <= 0 || size > MAX_BYTES) return;
            ByteBuffer data = BufferUtils.createByteBuffer(size);
            IntBuffer written = BufferUtils.createIntBuffer(1), format = BufferUtils.createIntBuffer(1);
            GL41.glGetProgramBinary(program.getId(), written, format, data);
            int length = written.get(0);
            if (length <= 0 || length > size) return;
            byte[] bytes = new byte[length]; data.position(0); data.get(bytes);
            Path path = cachePath(key); Files.createDirectories(path.getParent());
            temporary = Files.createTempFile(path.getParent(), "program-", ".tmp");
            try (DataOutputStream out = new DataOutputStream(Files.newOutputStream(temporary))) {
                out.writeInt(MAGIC); out.writeInt(format.get(0)); out.writeInt(length); out.write(bytes);
            }
            try { Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE); }
            catch (java.nio.file.AtomicMoveNotSupportedException ignored) { Files.move(temporary, path, StandardCopyOption.REPLACE_EXISTING); }
        } catch (IOException | RuntimeException | LinkageError failure) {
            MainMod.LOGGER.debug("[ShaderPrecompile] Could not save program binary", failure);
        } finally {
            if (temporary != null) try { Files.deleteIfExists(temporary); } catch (IOException ignored) { }
        }
    }

    private static Path cachePath(String key) {
        return MinecraftReflectionCompat.gameDir(MinecraftReflectionCompat.minecraft()).toPath()
                .resolve("config/ausm/shader-program-cache").resolve(key + ".bin");
    }

    public static void prune() {
        Path directory = cachePath("placeholder").getParent();
        if (!Files.isDirectory(directory)) return;
        try (var files = Files.list(directory)) {
            var entries = files.filter(p -> p.getFileName().toString().endsWith(".bin"))
                    .sorted(java.util.Comparator.comparingLong(ShaderProgramBinaryCache::modifiedTime)).toList();
            long total = 0;
            for (Path entry : entries) total += Files.size(entry);
            int count = entries.size();
            for (Path entry : entries) {
                if (total <= 512L * 1024 * 1024 && count <= 4096) break;
                long size = Files.size(entry);
                if (Files.deleteIfExists(entry)) { total -= size; count--; }
            }
        } catch (IOException failure) {
            MainMod.LOGGER.debug("[ShaderPrecompile] Could not prune program cache", failure);
        }
    }

    private static long modifiedTime(Path path) {
        try { return Files.getLastModifiedTime(path).toMillis(); }
        catch (IOException ignored) { return 0L; }
    }

    private static synchronized String modVersions() {
        if (modVersions == null) {
            TreeMap<String, String> versions = new TreeMap<>();
            net.minecraftforge.fml.common.Loader.instance().getIndexedModList()
                    .forEach((id, mod) -> versions.put(id, mod.getVersion()));
            modVersions = versions.toString();
        }
        return modVersions;
    }

    private static synchronized String jarDigest() {
        if (jarDigestChecked) return jarDigest;
        jarDigestChecked = true;
        try {
            java.net.URL location = ShaderProgramBinaryCache.class.getProtectionDomain().getCodeSource().getLocation();
            String external = location.toExternalForm();
            if (external.startsWith("jar:")) {
                external = external.substring(4);
                int separator = external.indexOf("!/");
                if (separator >= 0) external = external.substring(0, separator);
            }
            Path jar = Path.of(java.net.URI.create(external));
            if (!Files.isRegularFile(jar)) return null; // Development class directories are not immutable.
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (var input = Files.newInputStream(jar)) { input.transferTo(new java.security.DigestOutputStream(java.io.OutputStream.nullOutputStream(), digest)); }
            jarDigest = HexFormat.of().formatHex(digest.digest());
        } catch (Exception failure) {
            MainMod.LOGGER.debug("[ShaderPrecompile] Unable to identify AUSM jar for binary caching", failure);
        }
        return jarDigest;
    }
}
