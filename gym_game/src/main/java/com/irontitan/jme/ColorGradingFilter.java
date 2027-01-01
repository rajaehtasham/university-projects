package com.irontitan.jme;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.Vector2f;
import com.jme3.post.Filter;
import com.jme3.renderer.RenderManager;
import com.jme3.renderer.ViewPort;

/**
 * Phase 7 Post-Processing ACES Filmic Tone Mapping, Contrast-Adaptive Sharpening (CAS),
 * and Natural Color Grading filter with full MSAA compatibility.
 */
public class ColorGradingFilter extends Filter {

    private float exposure = 1.08f;
    private float contrast = 1.04f;
    private float saturation = 1.05f;
    private float vignetteStrength = 0.08f;
    private float sharpenStrength = 0.16f;
    private final Vector2f texelSize = new Vector2f(1f / 1920f, 1f / 1080f);

    public ColorGradingFilter() {
        super("ColorGradingFilter");
    }

    @Override
    protected void initFilter(AssetManager manager, RenderManager renderManager,
                              ViewPort vp, int w, int h) {
        texelSize.set(1f / Math.max(1, w), 1f / Math.max(1, h));
        material = new Material(manager, "Shaders/Post/ColorGrading.j3md");
        material.setFloat("Exposure", exposure);
        material.setFloat("Contrast", contrast);
        material.setFloat("Saturation", saturation);
        material.setFloat("VignetteStrength", vignetteStrength);
        material.setFloat("SharpenStrength", sharpenStrength);
        material.setVector2("TexelSize", texelSize);
    }

    @Override
    protected Material getMaterial() {
        return material;
    }

    public void setExposure(float exposure) {
        this.exposure = exposure;
        if (material != null) material.setFloat("Exposure", exposure);
    }

    public void setContrast(float contrast) {
        this.contrast = contrast;
        if (material != null) material.setFloat("Contrast", contrast);
    }

    public void setSaturation(float saturation) {
        this.saturation = saturation;
        if (material != null) material.setFloat("Saturation", saturation);
    }

    public void setVignetteStrength(float vignetteStrength) {
        this.vignetteStrength = vignetteStrength;
        if (material != null) material.setFloat("VignetteStrength", vignetteStrength);
    }

    public void setSharpenStrength(float sharpenStrength) {
        this.sharpenStrength = sharpenStrength;
        if (material != null) material.setFloat("SharpenStrength", sharpenStrength);
    }
}
