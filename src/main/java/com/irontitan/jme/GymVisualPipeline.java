package com.irontitan.jme;

import com.jme3.asset.AssetManager;
import com.jme3.light.AmbientLight;
import com.jme3.light.DirectionalLight;
import com.jme3.light.PointLight;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.post.FilterPostProcessor;
import com.jme3.post.filters.BloomFilter;
import com.jme3.post.filters.FXAAFilter;
import com.jme3.post.filters.FogFilter;
import com.jme3.post.filters.ToneMapFilter;
import com.jme3.post.ssao.SSAOFilter;
import com.jme3.renderer.ViewPort;
import com.jme3.scene.Node;
import com.jme3.shadow.DirectionalLightShadowFilter;
import com.jme3.shadow.EdgeFilteringMode;

/**
 * Manages Step 3B lighting, shadows, and FilterPostProcessor stack
 * (Bloom, SSAO, FXAA, ToneMap, Fog, ColorGrading) with F4 High/Low quality toggle.
 */
public class GymVisualPipeline {

    private final DirectionalLight keyLight = new DirectionalLight();
    private final FilterPostProcessor fpp;
    private final DirectionalLightShadowFilter shadowFilter;
    private final SSAOFilter ssaoFilter;
    private final BloomFilter bloomFilter;
    private final FXAAFilter fxaaFilter;

    private boolean highQuality = true;

    public GymVisualPipeline(AssetManager assetManager, ViewPort viewPort, Node rootNode) {
        setupLights(rootNode);

        fpp = new FilterPostProcessor(assetManager);

        shadowFilter = new DirectionalLightShadowFilter(assetManager, 1024, 2);
        shadowFilter.setLight(keyLight);
        shadowFilter.setEdgeFilteringMode(EdgeFilteringMode.PCF4);
        shadowFilter.setShadowIntensity(0.45f);
        shadowFilter.setLambda(0.65f);
        fpp.addFilter(shadowFilter);

        ssaoFilter = new SSAOFilter(2.2f, 1.8f, 0.35f, 0.1f);
        fpp.addFilter(ssaoFilter);

        bloomFilter = new BloomFilter(BloomFilter.GlowMode.Scene);
        bloomFilter.setBloomIntensity(0.45f);
        bloomFilter.setExposurePower(3.0f);
        bloomFilter.setBlurScale(1.2f);
        fpp.addFilter(bloomFilter);

        FogFilter fogFilter = new FogFilter(new ColorRGBA(0.08f, 0.10f, 0.14f, 1.0f), 0.38f, 46.0f);
        fpp.addFilter(fogFilter);

        ToneMapFilter toneMapFilter = new ToneMapFilter(new Vector3f(1.1f, 1.1f, 1.1f));
        fpp.addFilter(toneMapFilter);

        ColorGradingFilter colorGradingFilter = new ColorGradingFilter();
        fpp.addFilter(colorGradingFilter);

        fxaaFilter = new FXAAFilter();
        fpp.addFilter(fxaaFilter);

        viewPort.addProcessor(fpp);
    }

    private void setupLights(Node rootNode) {
        // Soft ambient fill
        AmbientLight ambient = new AmbientLight();
        ambient.setColor(new ColorRGBA(0.42f, 0.45f, 0.52f, 1.0f));
        rootNode.addLight(ambient);

        // Warm key directional light
        keyLight.setDirection(new Vector3f(-0.42f, -0.85f, -0.32f).normalizeLocal());
        keyLight.setColor(new ColorRGBA(1.05f, 0.96f, 0.84f, 1.0f));
        rootNode.addLight(keyLight);

        // Soft cool fill/rim directional light so character faces stay readable from all angles
        DirectionalLight fillLight = new DirectionalLight();
        fillLight.setDirection(new Vector3f(0.45f, -0.55f, 0.45f).normalizeLocal());
        fillLight.setColor(new ColorRGBA(0.38f, 0.44f, 0.54f, 1.0f));
        rootNode.addLight(fillLight);

        // Zone accent PointLights
        // 1. Weights Area: warm orange
        addZonePointLight(rootNode, GymZoneBuilder.toWorldX(330), 4.2f, GymZoneBuilder.toWorldZ(260),
                new ColorRGBA(1.4f, 0.82f, 0.38f, 1f), 16f);
        // 2. Cardio Zone: cool blue
        addZonePointLight(rootNode, GymZoneBuilder.toWorldX(300), 4.2f, GymZoneBuilder.toWorldZ(780),
                new ColorRGBA(0.45f, 0.88f, 1.45f, 1f), 16f);
        // 3. Recovery Lounge: warm amber/emerald
        addZonePointLight(rootNode, GymZoneBuilder.toWorldX(900), 4.2f, GymZoneBuilder.toWorldZ(820),
                new ColorRGBA(0.95f, 1.05f, 0.72f, 1f), 14f);
        // 4. Boxing & Combat Zone: red accent
        addZonePointLight(rootNode, GymZoneBuilder.toWorldX(1440), 4.4f, GymZoneBuilder.toWorldZ(820),
                new ColorRGBA(1.50f, 0.38f, 0.34f, 1f), 16f);
        // 5. Wall poster gallery accent lights
        addZonePointLight(rootNode, -6.2f, 3.1f, -IronTitan3DApp.GYM_DEPTH * 0.5f + 1.5f,
                new ColorRGBA(1.15f, 1.00f, 0.78f, 1f), 9f);
        addZonePointLight(rootNode, 6.8f, 3.1f, -IronTitan3DApp.GYM_DEPTH * 0.5f + 1.5f,
                new ColorRGBA(1.10f, 0.98f, 0.85f, 1f), 9f);
        addZonePointLight(rootNode, -IronTitan3DApp.GYM_WIDTH * 0.5f + 1.5f, 3.1f, 2.5f,
                new ColorRGBA(0.95f, 1.05f, 1.15f, 1f), 10f);
        addZonePointLight(rootNode, IronTitan3DApp.GYM_WIDTH * 0.5f - 1.5f, 3.1f, 2.5f,
                new ColorRGBA(1.15f, 0.92f, 0.85f, 1f), 10f);
    }

    private void addZonePointLight(Node rootNode, float x, float y, float z, ColorRGBA color, float radius) {
        PointLight light = new PointLight();
        light.setPosition(new Vector3f(x, y, z));
        light.setColor(color);
        light.setRadius(radius);
        rootNode.addLight(light);
    }

    public void setHighQuality(boolean high) {
        this.highQuality = high;
        shadowFilter.setEnabled(high);
        ssaoFilter.setEnabled(high);
        bloomFilter.setEnabled(high);
        fxaaFilter.setEnabled(high);
    }

    public boolean isHighQuality() {
        return highQuality;
    }

    public boolean toggleQuality() {
        setHighQuality(!highQuality);
        return highQuality;
    }
}
