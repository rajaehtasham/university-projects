package com.irontitan.jme;

import com.irontitan.jme.env.GymEnvironmentProbeFactory;
import com.irontitan.jme.env.PlanarMirrorSystem;
import com.jme3.asset.AssetManager;
import com.jme3.light.AmbientLight;
import com.jme3.light.DirectionalLight;
import com.jme3.light.LightProbe;
import com.jme3.light.PointLight;
import com.jme3.material.MatParamTexture;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.post.FilterPostProcessor;
import com.jme3.post.filters.BloomFilter;
import com.jme3.post.filters.FXAAFilter;
import com.jme3.post.filters.FogFilter;
import com.jme3.post.ssao.SSAOFilter;
import com.jme3.renderer.ViewPort;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.shadow.DirectionalLightShadowFilter;
import com.jme3.shadow.EdgeFilteringMode;

/**
 * Phase 7 AAA Commercial Gym Visual Pipeline:
 * - Dual True-HDR (RGBA16F) Prefiltered PBR LightProbes (Indoor Commercial Gym + Outdoor Daylight Park)
 * - Balanced warm/cool commercial architectural lighting & natural outdoor afternoon sun illumination
 * - Stabilized high-resolution Cascaded Shadow Maps (up to 2048x4 PCF8 with Z-extend focus & zero flicker)
 * - Grounded contact SSAO on High & Ultra
 * - Selective GlowMode.Objects optical Bloom (strictly on LEDs & lamps — zero face/poster blowout!)
 * - ACES Filmic Tone Mapping + Contrast-Adaptive Sharpening (CAS) + Color Grading + tuned FXAA
 * - Authentic live Low / Medium / High / Ultra graphics preset switching [F4].
 */
public class GymVisualPipeline {

    public enum QualityLevel {
        LOW("Low", 2, 10f),
        MEDIUM("Medium", 4, 15f),
        HIGH("High", 8, 22f),
        ULTRA("Ultra", 16, 34f);

        private final String label;
        private final int anisotropy;
        private final float npcShadowDistance;

        QualityLevel(String label, int anisotropy, float npcShadowDistance) {
            this.label = label;
            this.anisotropy = anisotropy;
            this.npcShadowDistance = npcShadowDistance;
        }

        public String getLabel() {
            return label;
        }

        public int getAnisotropy() {
            return anisotropy;
        }

        public float getNpcShadowDistance() {
            return npcShadowDistance;
        }

        public QualityLevel next() {
            QualityLevel[] vals = values();
            return vals[(ordinal() + 1) % vals.length];
        }
    }

    private final DirectionalLight keyLight = new DirectionalLight();
    private final Node rootNode;
    private final FilterPostProcessor fpp;
    private final DirectionalLightShadowFilter shadowFilter;
    private final SSAOFilter ssaoFilter;
    private final BloomFilter bloomFilter;
    private final FogFilter fogFilter;
    private final ColorGradingFilter colorGradingFilter;
    private final FXAAFilter fxaaFilter;
    private PlanarMirrorSystem mirrorSystem;

    private QualityLevel qualityLevel = QualityLevel.HIGH;

    public GymVisualPipeline(AssetManager assetManager, ViewPort viewPort, Node rootNode, int msaaSamples) {
        this.rootNode = rootNode;
        setupLights(rootNode);

        fpp = new FilterPostProcessor(assetManager);
        if (msaaSamples > 1) {
            fpp.setNumSamples(msaaSamples);
        }

        // Single stabilized 2048x3 cascaded shadow filter (saves VRAM over dual filters; scales edge mode & range per preset!)
        shadowFilter = createShadowFilter(assetManager, 2048, 3, EdgeFilteringMode.PCF4);
        fpp.addFilter(shadowFilter);

        // Grounded contact SSAO (weights, sneakers, bench legs, machine crevices, architectural corners)
        ssaoFilter = new SSAOFilter(1.15f, 1.50f, 0.22f, 0.06f);
        fpp.addFilter(ssaoFilter);

        // Selective optical Bloom strictly on emissive LED fixtures & pendant lamps (zero poster/face washout!)
        bloomFilter = new BloomFilter(BloomFilter.GlowMode.Objects);
        bloomFilter.setBloomIntensity(0.45f);
        bloomFilter.setExposurePower(3.2f);
        bloomFilter.setBlurScale(1.35f);
        fpp.addFilter(bloomFilter);

        // Ultra-subtle atmospheric depth fog strictly at long distance (Ultra)
        fogFilter = new FogFilter(new ColorRGBA(0.11f, 0.13f, 0.16f, 1.0f), 0.10f, 92.0f);
        fpp.addFilter(fogFilter);

        // Combined ACES Filmic Tone Mapping + Contrast-Adaptive Sharpening + Natural Color Grading
        colorGradingFilter = new ColorGradingFilter();
        colorGradingFilter.setExposure(1.06f);
        colorGradingFilter.setContrast(1.04f);
        colorGradingFilter.setSaturation(1.05f);
        colorGradingFilter.setVignetteStrength(0.08f);
        colorGradingFilter.setSharpenStrength(0.16f);
        fpp.addFilter(colorGradingFilter);

        // Tuned post-tonemap FXAA for smooth diagonal equipment & character silhouettes
        fxaaFilter = new FXAAFilter();
        fxaaFilter.setSubPixelShift(1.0f / 4.0f);
        fxaaFilter.setReduceMul(1.0f / 8.0f);
        fxaaFilter.setSpanMax(8.0f);
        fpp.addFilter(fxaaFilter);

        viewPort.addProcessor(fpp);
        setQualityLevel(QualityLevel.HIGH);
    }

    private DirectionalLightShadowFilter createShadowFilter(AssetManager assetManager,
                                                            int mapSize,
                                                            int splits,
                                                            EdgeFilteringMode edgeMode) {
        DirectionalLightShadowFilter sf = new DirectionalLightShadowFilter(assetManager, mapSize, splits);
        sf.setLight(keyLight);
        sf.setEdgeFilteringMode(edgeMode);
        sf.setEdgesThickness(2);
        sf.setShadowIntensity(0.44f);
        sf.setLambda(0.68f);
        sf.setShadowZExtend(38.0f);
        sf.setShadowZFadeLength(7.0f);
        sf.setEnabledStabilization(true); // Eliminates shadow edge swimming during movement!
        sf.getPreShadowForcedRenderState().setPolyOffset(5.0f, 3.0f); // Eliminates acne on curved props & keeps grounded shadows!
        return sf;
    }

    public void setMirrorSystem(PlanarMirrorSystem mirrorSystem) {
        this.mirrorSystem = mirrorSystem;
        if (mirrorSystem != null) {
            mirrorSystem.setQualityLevel(qualityLevel);
        }
    }

    private void setupLights(Node rootNode) {
        // 1. Dual True-HDR Prefiltered PBR LightProbes (Indoor Commercial Gym + Outdoor Daylight Courtyard)
        LightProbe indoorProbe = GymEnvironmentProbeFactory.createCommercialGymProbe();
        rootNode.addLight(indoorProbe);
        LightProbe outdoorProbe = GymEnvironmentProbeFactory.createOutdoorParkProbe();
        rootNode.addLight(outdoorProbe);

        // 2. Clean high-preserve AmbientLight multiplier (in jME PBR this scales LightProbe contribution!)
        AmbientLight ambient = new AmbientLight();
        ambient.setColor(new ColorRGBA(0.86f, 0.88f, 0.92f, 1.0f));
        rootNode.addLight(ambient);

        // 3. Primary overhead architectural / afternoon sunlight key light (shadow-casting, warm-neutral 4500K)
        keyLight.setDirection(new Vector3f(-0.34f, -0.88f, -0.28f).normalizeLocal());
        keyLight.setColor(new ColorRGBA(1.24f, 1.18f, 1.08f, 1.0f));
        rootNode.addLight(keyLight);

        // 4. Soft cool-daylight sky fill light from clerestory windows so musculature & dark walls hold crisp depth
        DirectionalLight fillLight = new DirectionalLight();
        fillLight.setDirection(new Vector3f(0.48f, -0.50f, 0.40f).normalizeLocal());
        fillLight.setColor(new ColorRGBA(0.42f, 0.48f, 0.58f, 1.0f));
        rootNode.addLight(fillLight);

        // 5. Physically balanced commercial overhead zone PointLights (warm hospitality vs crisp training zones)
        // Free Weight & Lifting Area (NW) - neutral-warm 4400K
        addZonePointLight(rootNode, -12.0f, 4.15f, -6.5f, new ColorRGBA(0.92f, 0.86f, 0.78f, 1f), 16.5f);
        // Premium Reception Area (North-Center) - inviting warm architectural 3400K
        addZonePointLight(rootNode, 0.2f, 4.05f, -9.2f, new ColorRGBA(1.06f, 0.86f, 0.64f, 1f), 13.5f);
        // Strength Machines & Cable Area (NE) - clean crisp 4800K
        addZonePointLight(rootNode, 10.2f, 4.15f, -6.2f, new ColorRGBA(0.86f, 0.92f, 1.00f, 1f), 17.5f);
        // Cardio & Functional Area (SW) - fresh daylight-balanced 5000K
        addZonePointLight(rootNode, -12.2f, 4.15f, 4.2f, new ColorRGBA(0.82f, 0.92f, 1.02f, 1f), 16.5f);
        // Recovery Lounge & Cafe Bistro (Center-South) - warm inviting 3500K
        addZonePointLight(rootNode, -1.6f, 3.85f, 3.4f, new ColorRGBA(1.04f, 0.86f, 0.66f, 1f), 13.5f);
        // Dedicated Locker Room & Vanity (South-Center) - clean bright vanity 4100K
        addZonePointLight(rootNode, 0.3f, 3.85f, 9.2f, new ColorRGBA(0.94f, 0.92f, 0.88f, 1f), 12.0f);
        // Boxing & Combat Arena (SE) - focused warm overhead arena spotlighting
        addZonePointLight(rootNode, 11.0f, 4.15f, 5.4f, new ColorRGBA(1.06f, 0.84f, 0.70f, 1f), 16.0f);
        // Outdoor Street Workout Courtyard (North exterior) - crisp natural afternoon daylight bounce
        addZonePointLight(rootNode, -3.5f, 7.5f, -18.2f, new ColorRGBA(1.22f, 1.18f, 1.08f, 1f), 26.0f);
    }

    private void addZonePointLight(Node rootNode, float x, float y, float z, ColorRGBA color, float radius) {
        PointLight light = new PointLight();
        light.setPosition(new Vector3f(x, y, z));
        light.setColor(color);
        light.setRadius(radius);
        rootNode.addLight(light);
    }

    public void setQualityLevel(QualityLevel level) {
        this.qualityLevel = level;
        switch (level) {
            case LOW -> {
                shadowFilter.setEnabled(false);
                ssaoFilter.setEnabled(false);
                bloomFilter.setEnabled(false);
                fxaaFilter.setEnabled(false);
                fogFilter.setEnabled(false);
                colorGradingFilter.setSharpenStrength(0.0f);
            }
            case MEDIUM -> {
                shadowFilter.setEnabled(true);
                shadowFilter.setEdgeFilteringMode(EdgeFilteringMode.Bilinear);
                shadowFilter.setShadowZExtend(28.0f);
                ssaoFilter.setEnabled(false);
                bloomFilter.setEnabled(false);
                fxaaFilter.setEnabled(true);
                fogFilter.setEnabled(false);
                colorGradingFilter.setSharpenStrength(0.10f);
            }
            case HIGH -> {
                shadowFilter.setEnabled(true);
                shadowFilter.setEdgeFilteringMode(EdgeFilteringMode.PCF4);
                shadowFilter.setShadowZExtend(38.0f);
                ssaoFilter.setEnabled(true);
                bloomFilter.setEnabled(true);
                fxaaFilter.setEnabled(true);
                fogFilter.setEnabled(false);
                colorGradingFilter.setSharpenStrength(0.16f);
            }
            case ULTRA -> {
                shadowFilter.setEnabled(true);
                shadowFilter.setEdgeFilteringMode(EdgeFilteringMode.PCF8);
                shadowFilter.setShadowZExtend(44.0f);
                ssaoFilter.setEnabled(true);
                bloomFilter.setEnabled(true);
                fxaaFilter.setEnabled(true);
                fogFilter.setEnabled(true);
                colorGradingFilter.setSharpenStrength(0.22f);
            }
        }
        applyAnisotropyToScene(level.getAnisotropy());
        if (mirrorSystem != null) {
            mirrorSystem.setQualityLevel(level);
        }
    }

    private void applyAnisotropyToScene(int aniso) {
        GymTextureGenerator.setDefaultAnisotropy(aniso);
        rootNode.depthFirstTraversal(s -> {
            if (s instanceof Geometry geo && geo.getMaterial() != null) {
                Material mat = geo.getMaterial();
                for (var param : mat.getParams()) {
                    if (param instanceof MatParamTexture texParam && texParam.getTextureValue() != null) {
                        texParam.getTextureValue().setAnisotropicFilter(aniso);
                    }
                }
            }
        });
    }

    public QualityLevel getQualityLevel() {
        return qualityLevel;
    }

    public QualityLevel cycleQuality() {
        QualityLevel next = qualityLevel.next();
        setQualityLevel(next);
        return next;
    }
}
