package com.luna.ausm.impl.pipeline;

import com.luna.ausm.api.pipeline.pack.ShaderComputeDirectives;
import com.luna.ausm.api.pipeline.shader.ComputeProgramSource;
import com.luna.ausm.api.pipeline.shader.ProgramArrayId;
import com.luna.ausm.api.pipeline.shader.RenderPass;
import com.luna.ausm.impl.pipeline.pack.ShaderProperties;
import java.util.List;

/**
 * Static source-selection rules for indexed program arrays.
 */
public final class PipelineProgramArrayRules {
    private PipelineProgramArrayRules() {
    }

    static int computeSourceCount(ShaderComputeDirectives directives) {
        if (directives == null) return 0;
        int count = directives.shadowComputes().size() + directives.finalComputes().size();
        for (List<ComputeProgramSource> sources : directives.computeArrays().values()) count += sources.size();
        return count;
    }

    public static int index(ProgramArrayId arrayId, String sourceName) {
        ShaderProperties.ProgramArrayKey key = ShaderProperties.ProgramArrayKey.parse(sourceName);
        return key == null || key.arrayId() != arrayId ? 0 : key.index();
    }

    public static boolean shouldCompile(ProgramArrayId arrayId, int index) {
        return switch (arrayId) {
            case SETUP, BEGIN, SHADOWCOMP -> true;
            case PREPARE -> index >= 1;
            case DEFERRED -> index >= RenderPass.DEFERRED_PASSES.length;
            case COMPOSITE -> index >= RenderPass.COMPOSITE_PASSES.length;
        };
    }

    public static RenderPass bindingPass(ProgramArrayId arrayId) {
        return switch (arrayId) {
            case SETUP, BEGIN, PREPARE -> RenderPass.PREPARE;
            case DEFERRED -> RenderPass.DEFERRED;
            case COMPOSITE -> RenderPass.COMPOSITE;
            case SHADOWCOMP -> RenderPass.SHADOW;
        };
    }
}
