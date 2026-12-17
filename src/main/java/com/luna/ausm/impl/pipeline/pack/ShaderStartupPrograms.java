package com.luna.ausm.impl.pipeline.pack;

import com.luna.ausm.api.pipeline.shader.RenderPass;
import com.luna.ausm.api.pipeline.shader.ShaderProgramSource;
import com.luna.ausm.api.pipeline.shader.ComputeProgramSource;
import com.luna.ausm.api.pipeline.shader.ProgramArrayId;
import com.luna.ausm.impl.MainMod;
import com.luna.ausm.impl.pipeline.PipelineProgramArrayRules;
import com.luna.ausm.impl.pipeline.shader.ComputeProgram;
import com.luna.ausm.impl.pipeline.shader.ShaderCompiler;
import com.luna.ausm.impl.pipeline.shader.ShaderProgram;
import com.luna.ausm.impl.pipeline.shader.ShaderProgramSet;
import com.luna.ausm.impl.pipeline.shader.ShaderProgramBinaryCache;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/** Render-thread-owned programs compiled before the first world is opened. */
public final class ShaderStartupPrograms {
    private static final Map<String, Map<RenderPass, ShaderProgram>> PROGRAMS = new HashMap<>();
    private static final Map<String, ShaderProgramSet> PROGRAM_SETS = new HashMap<>();
    private static final Map<String, Map<String, ShaderProgram>> EXTRA_PROGRAMS = new HashMap<>();
    private static final Map<String, Map<String, ComputeProgram>> COMPUTE_PROGRAMS = new HashMap<>();
    private ShaderStartupPrograms() {}

    public static void compile(String key, ShaderPack pack, ShaderProperties properties, java.util.function.Consumer<String> progress) {
        Map<RenderPass, ShaderProgram> programs = new EnumMap<>(RenderPass.class);
        Map<String, ShaderProgram> extras = new HashMap<>();
        Map<String, ComputeProgram> computes = new HashMap<>();
        try {
            int binaryHits = 0;
            ShaderProgramSet set = ShaderProgramSet.load(pack, properties);
            ShaderPackDirectives directives = properties.packDirectives().withComputeDirectives(set.computeDirectives());
            directives = directives.withCapabilities(ShaderPipelineCapabilities.from(directives)
                    .withGeometry(set.hasGeometrySources()).withTessellation(set.hasTessellationSources()));
            for (RenderPass pass : RenderPass.values()) {
                ShaderProgramSource source = set.source(pass.programId());
                boolean finalSource = pass == RenderPass.FINAL
                        && (source.fragmentPath() != null || source.fragmentSource() != null);
                if (!properties.isProgramEnabled(pass) && !finalSource) continue;
                progress.accept(pass.getProgramName());
                String binaryKey = ShaderProgramBinaryCache.key(key, pass, source, properties, directives);
                ShaderProgram program = ShaderProgramBinaryCache.load(binaryKey, pass.getProgramName(), source);
                if (program != null) {
                    binaryHits++;
                } else {
                    ShaderProgramBinaryCache.setWriting(binaryKey != null);
                    try {
                        program = ShaderCompiler.compilePass(pack, pass, properties, source, directives);
                    } finally {
                        ShaderProgramBinaryCache.setWriting(false);
                    }
                    if (program != null) ShaderProgramBinaryCache.save(binaryKey, program);
                }
                if (program != null) programs.put(pass, program);
            }
            for (ProgramArrayId array : ProgramArrayId.values()) {
                RenderPass binding = PipelineProgramArrayRules.bindingPass(array);
                for (ShaderProgramSource source : set.programArray(array)) {
                    int index = PipelineProgramArrayRules.index(array, source.name());
                    if (!source.hasAnyStage() || !properties.isProgramArrayEnabled(array, source.name())
                            || !PipelineProgramArrayRules.shouldCompile(array, index)) continue;
                    progress.accept(source.name());
                    String binaryKey = ShaderProgramBinaryCache.key(key + "|array=" + array, binding, source, properties, directives);
                    ShaderProgram program = ShaderProgramBinaryCache.load(binaryKey, source.name(), source);
                    if (program != null) binaryHits++;
                    else {
                        ShaderProgramBinaryCache.setWriting(binaryKey != null);
                        try { program = ShaderCompiler.compileSource(pack, properties, source, binding, directives); }
                        finally { ShaderProgramBinaryCache.setWriting(false); }
                        if (program != null) ShaderProgramBinaryCache.save(binaryKey, program);
                    }
                    if (program != null) extras.put(extraKey(array, source.name()), program);
                }
            }
            if (org.lwjgl.opengl.GLContext.getCapabilities().OpenGL43
                    || org.lwjgl.opengl.GLContext.getCapabilities().GL_ARB_compute_shader) {
                for (ProgramArrayId array : ProgramArrayId.values()) {
                    for (ComputeProgramSource source : set.computeArray(array)) {
                        if (!properties.isProgramArrayEnabled(array, source.name())) continue;
                        progress.accept(source.name());
                        ComputeProgram program = ComputeProgram.compile(pack, properties, source, directives);
                        if (program != null) computes.put(computeKey(array, source), program);
                    }
                }
                for (ComputeProgramSource source : set.shadowComputes()) {
                    progress.accept(source.name());
                    ComputeProgram program = ComputeProgram.compile(pack, properties, source, directives);
                    if (program != null) computes.put(computeKey(null, source), program);
                }
                for (ComputeProgramSource source : set.finalComputes()) {
                    progress.accept(source.name());
                    ComputeProgram program = ComputeProgram.compile(pack, properties, source, directives);
                    if (program != null) computes.put(computeKey(null, source), program);
                }
            }
            Map<RenderPass, ShaderProgram> previous = PROGRAMS.put(key, programs);
            if (previous != null) previous.values().forEach(ShaderProgram::delete);
            if (programs.isEmpty()) PROGRAMS.remove(key);
            Map<String, ShaderProgram> oldExtras = EXTRA_PROGRAMS.put(key, extras);
            if (oldExtras != null) oldExtras.values().forEach(ShaderProgram::delete);
            if (extras.isEmpty()) EXTRA_PROGRAMS.remove(key);
            Map<String, ComputeProgram> oldComputes = COMPUTE_PROGRAMS.put(key, computes);
            if (oldComputes != null) oldComputes.values().forEach(ComputeProgram::delete);
            if (computes.isEmpty()) COMPUTE_PROGRAMS.remove(key);
            PROGRAM_SETS.put(key, set);
            MainMod.LOGGER.info("[ShaderPrecompile] Prepared {} programs, {} indexed, {} compute ({} loaded from disk) for {}",
                    programs.size(), extras.size(), computes.size(), binaryHits, key);
        } catch (RuntimeException | LinkageError failure) {
            programs.values().forEach(ShaderProgram::delete);
            extras.values().forEach(ShaderProgram::delete);
            computes.values().forEach(ComputeProgram::delete);
            MainMod.LOGGER.warn("[ShaderPrecompile] Startup compilation failed for {}; normal loading will retry", key, failure);
        }
    }

    public static ShaderProgram take(String key, RenderPass pass) {
        if (key == null) return null;
        Map<RenderPass, ShaderProgram> programs = PROGRAMS.get(key);
        if (programs == null) return null;
        ShaderProgram program = programs.remove(pass);
        if (programs.isEmpty()) PROGRAMS.remove(key);
        return program;
    }

    public static boolean hasPrograms() { return !PROGRAMS.isEmpty() || !EXTRA_PROGRAMS.isEmpty() || !COMPUTE_PROGRAMS.isEmpty(); }

    public static ShaderProgramSet takeProgramSet(String key) { return PROGRAM_SETS.remove(key); }

    public static ShaderProgram takeExtra(String key, ProgramArrayId array, String name) {
        Map<String, ShaderProgram> entries = EXTRA_PROGRAMS.get(key);
        if (entries == null) return null;
        ShaderProgram program = entries.remove(extraKey(array, name));
        if (entries.isEmpty()) EXTRA_PROGRAMS.remove(key);
        return program;
    }

    public static ComputeProgram takeCompute(String key, ProgramArrayId array, ComputeProgramSource source) {
        Map<String, ComputeProgram> entries = COMPUTE_PROGRAMS.get(key);
        if (entries == null) return null;
        ComputeProgram program = entries.remove(computeKey(array, source));
        if (entries.isEmpty()) COMPUTE_PROGRAMS.remove(key);
        return program;
    }

    private static String extraKey(ProgramArrayId array, String name) { return array.name() + ':' + name; }
    private static String computeKey(ProgramArrayId array, ComputeProgramSource source) {
        return (array == null ? "standalone" : array.name()) + ':' + source.path();
    }

    public static void clear() {
        PROGRAMS.values().forEach(programs -> programs.values().forEach(ShaderProgram::delete));
        PROGRAMS.clear();
        PROGRAM_SETS.clear();
        EXTRA_PROGRAMS.values().forEach(programs -> programs.values().forEach(ShaderProgram::delete));
        EXTRA_PROGRAMS.clear();
        COMPUTE_PROGRAMS.values().forEach(programs -> programs.values().forEach(ComputeProgram::delete));
        COMPUTE_PROGRAMS.clear();
    }
}
