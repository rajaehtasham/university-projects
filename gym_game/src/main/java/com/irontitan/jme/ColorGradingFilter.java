package com.irontitan.jme;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.post.Filter;
import com.jme3.renderer.RenderManager;
import com.jme3.renderer.ViewPort;

/**
 * Custom post-processing color grading & subtle vignette filter tuned for a bright,
 * modern commercial gym with lifted shadows and natural contrast.
 */
public class ColorGradingFilter extends Filter {

    private float exposure = 1.22f;
    private float contrast = 1.04f;
    private float saturation = 1.10f;
    private float vignetteStrength = 0.12f;

    public ColorGradingFilter() {
        super("ColorGradingFilter");
    }

    @Override
    protected void initFilter(AssetManager manager, RenderManager renderManager,
                              ViewPort vp, int w, int h) {
        material = new Material(manager, "Shaders/Post/ColorGrading.j3md");
        material.setFloat("Exposure", exposure);
        material.setFloat("Contrast", contrast);
        material.setFloat("Saturation", saturation);
        material.setFloat("VignetteStrength", vignetteStrength);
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
}
