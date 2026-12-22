package io.github.z905888415_beep.x300camerapro;

import android.graphics.Bitmap;
import android.opengl.GLES20;
import android.opengl.GLUtils;

/** 录像画面送进编码器之前，用相机自带的 1024x32 颜色表上色。算法和取值方式与预览用的那张表一致。 */
final class LookPainter {
    private static final String VERTEX = "attribute vec4 aPos;varying vec2 vUv;"
            + "void main(){gl_Position=vec4(aPos.xy,0.0,1.0);vUv=aPos.zw;}";
    // The strip holds 32 tiles side by side: x = blue * 32 + red, y = green.
    private static final String FRAGMENT = "precision highp float;uniform sampler2D uTex;uniform sampler2D uLut;"
            + "uniform float uLevel;varying vec2 vUv;void main(){"
            + "vec4 c=texture2D(uTex,vUv);vec3 v=clamp(c.rgb,0.0,1.0);"
            + "float b=v.b*31.0,lo=floor(b),hi=min(lo+1.0,31.0);"
            + "vec2 p=vec2((v.r*31.0+0.5)/1024.0,(v.g*31.0+0.5)/32.0);"
            + "vec3 a=texture2D(uLut,vec2(p.x+lo/32.0,p.y)).rgb,d=texture2D(uLut,vec2(p.x+hi/32.0,p.y)).rgb;"
            + "gl_FragColor=vec4(mix(v,mix(a,d,b-lo),uLevel),c.a);}";
    private static final float[] QUAD = {-1, -1, 0, 0, 1, -1, 1, 0, -1, 1, 0, 1, 1, 1, 1, 1};

    private int program, buffer, table, output, target, width, height;
    private String loaded;
    private boolean broken;

    /** 返回上好色的贴图；没有滤镜或出错时把原图交回去，录像照常。 */
    int paint(int texture, int width, int height, AppLook look) {
        if (broken || look == null || look.level <= 0 || width <= 0 || height <= 0) return texture;
        GlState state = new GlState();
        try {
            if (program == 0) {
                program = GlState.program(VERTEX, FRAGMENT);
                buffer = GlState.vertices(QUAD);
            }
            if (!look.asset.equals(loaded)) load(look);
            if (target == 0 || this.width != width || this.height != height) resize(width, height);

            GLES20.glDisable(GLES20.GL_SCISSOR_TEST);
            GLES20.glDisable(GLES20.GL_BLEND);
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, target);
            GLES20.glViewport(0, 0, width, height);
            GLES20.glUseProgram(program);
            GLES20.glActiveTexture(GLES20.GL_TEXTURE1);
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, table);
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texture);
            GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uTex"), 0);
            GLES20.glUniform1i(GLES20.glGetUniformLocation(program, "uLut"), 1);
            GLES20.glUniform1f(GLES20.glGetUniformLocation(program, "uLevel"), look.level);
            GlState.quad(program, buffer, 0);
            return output;
        } catch (RuntimeException e) {
            broken = true;
            Trace.w("look: recording stays uncoloured: " + e);
            return texture;
        } finally {
            state.restore("look");
        }
    }

    private void load(AppLook look) {
        Bitmap strip = look.strip();
        if (strip == null) throw new IllegalStateException("no colour table " + look.asset);
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
        if (table == 0) table = GlState.texture();
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, table);
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, strip, 0);
        strip.recycle();
        loaded = look.asset;
        Trace.i("look: recording with " + look);
    }

    private void resize(int width, int height) {
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0);
        if (output == 0) output = GlState.texture();
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, output);
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, width, height, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null);
        if (target == 0) {
            int[] id = new int[1];
            GLES20.glGenFramebuffers(1, id, 0);
            target = id[0];
        }
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, target);
        GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, output, 0);
        int status = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER);
        if (status != GLES20.GL_FRAMEBUFFER_COMPLETE) {
            throw new IllegalStateException("framebuffer 0x" + Integer.toHexString(status) + " at " + width + "x" + height);
        }
        this.width = width;
        this.height = height;
    }
}
