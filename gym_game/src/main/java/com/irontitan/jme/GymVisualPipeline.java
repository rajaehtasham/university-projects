package com.irontitan.jme;

import com.jme3.asset.AssetManager;
import com.jme3.light.AmbientLight;
import com.jme3.light.DirectionalLight;
import com.jme3.light.PointLight;
import com.jme3.material.MatParamTexture;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.post.FilterPostProcessor;
import com.jme3.post.filters.BloomFilter;
import com.jme3.post.filters.FXAAFilter;
import com.jme3.post.filters.FogFilter;
import com.jme3.post.filters.ToneMapFilter;
import com.jme3.post.ssao.SSAOFilter;
import com.jme3.renderer.ViewPort;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.shadow.DirectionalLightShadowFilter;
import com.jme3.shadow.EdgeFilteringMode;

/**
 * Manages modern commercial gym lighting, soft shadows, SSAO, subtle bloom/fog,
 * color grading, FXAA, and live Low/Medium/High/Ultra graphics quality switching (F4).
 */
public class GymVisualPipeline {

    public enum QualityLevel {
        LOW("Low", 2),
        MEDIUM("Medium", 4),
        HIGH("High", 8),
        ULTRA("Ultra", 16);

        private final String label;
        private final int anisotropy;

        QualityLevel(String label, int anisotropy) {
            this.label = label;
            this.anisotropy = anisotropy;
        }

        public String getLabel() {
            return label;
        }

        public int getAnisotropy() {
            return anisotropy;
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
    private final FXAAFilter fxaaFilter;

    private QualityLevel qualityLevel = QualityLevel.HIGH;

    public GymVisualPipeline(AssetManager assetManager, ViewPort viewPort, Node rootNode, int msaaSamples) {
        this.rootNode = rootNode;
        setupLights(rootNode);

        fpp = new FilterPostProcessor(assetManager);

        // 1024x2 PCF4 shadow map on High (fast & soft on integrated GPUs; 2048 available on Ultra)
        shadowFilter = new DirectionalLightShadowFilter(assetManager, 1024, 2);
        shadowFilter.setLight(keyLight);
        shadowFilter.setEdgeFilteringMode(EdgeFilteringMode.PCF4);
        shadowFilter.setShadowIntensity(0.35f);
        shadowFilter.setLambda(0.60f);
        fpp.addFilter(shadowFilter);

        ssaoFilter = new SSAOFilter(2.2f, 1.5f, 0.28f, 0.08f);
        fpp.addFilter(ssaoFilter);

        // Subtle bloom so LED panels glow gently without blurring wall text
        bloomFilter = new BloomFilter(BloomFilter.GlowMode.Scene);
        bloomFilter.setBloomIntensity(0.22f);
        bloomFilter.setExposurePower(4.2f);
        bloomFilter.setBlurScale(1.0f);
        fpp.addFilter(bloomFilter);

        fogFilter = new FogFilter(new ColorRGBA(0.14f, 0.16f, 0.20f, 1.0f), 0.18f, 68.0f);
        fpp.addFilter(fogFilter);

        ToneMapFilter toneMapFilter = new ToneMapFilter(new Vector3f(1.08f, 1.08f, 1.08f));
        fpp.addFilter(toneMapFilter);

        ColorGradingFilter colorGradingFilter = new ColorGradingFilter();
        fpp.addFilter(colorGradingFilter);

        fxaaFilter = new FXAAFilter();
        fpp.addFilter(fxaaFilter);

        viewPort.addProcessor(fpp);
        setQualityLevel(QualityLevel.HIGH);
    }

    private void setupLights(Node rootNode) {
        // Balanced bright commercial gym ambient fill (no crushed blacks)
        AmbientLight ambient = new AmbientLight();
        ambient.setColor(new ColorRGBA(0.72f, 0.75f, 0.82f, 1.0f));
        rootNode.addLight(ambient);

        // Warm key directional light
        keyLight.setDirection(new Vector3f(-0.38f, -0.86f, -0.30f).normalizeLocal());
        keyLight.setColor(new ColorRGBA(1.25f, 1.20f, 1.10f, 1.0f));
        rootNode.addLight(keyLight);

        // Cool fill/rim directional light so character faces & musculature read cleanly from all angles
        DirectionalLight fillLight = new DirectionalLight();
        fillLight.setDirection(new Vector3f(0.42f, -0.58f, 0.42f).normalizeLocal());
        fillLight.setColor(new ColorRGBA(0.62f, 0.67f, 0.75f, 1.0f));
        rootNode.addLight(fillLight);

        // 4 clean zone PointLights (keeps PBR shading fast at 1080p while lighting every zone)
        addZonePointLight(rootNode, GymZoneBuilder.toWorldX(330), 4.4f, GymZoneBuilder.toWorldZ(260),
                new ColorRGBA(1.05f, 0.78f, 0.48f, 1f), 18f);
        addZonePointLight(rootNode, GymZoneBuilder.toWorldX(300), 4.4f, GymZoneBuilder.toWorldZ(780),
                new ColorRGBA(0.55f, 0.85f, 1.15f, 1f), 18f);
        addZonePointLight(rootNode, GymZoneBuilder.toWorldX(900), 4.4f, GymZoneBuilder.toWorldZ(820),
                new ColorRGBA(0.95f, 0.98f, 0.84f, 1f), 18f);
        addZonePointLight(rootNode, GymZoneBuilder.toWorldX(1440), 4.4f, GymZoneBuilder.toWorldZ(820),
                new ColorRGBA(1.10f, 0.52f, 0.48f, 1f), 18f);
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
            }
            case MEDIUM -> {
                shadowFilter.setEnabled(true);
                shadowFilter.setEdgeFilteringMode(EdgeFilteringMode.Bilinear);
                ssaoFilter.setEnabled(false);
                bloomFilter.setEnabled(true);
                fxaaFilter.setEnabled(true);
                fogFilter.setEnabled(true);
            }
            case HIGH -> {
                shadowFilter.setEnabled(true);
                shadowFilter.setEdgeFilteringMode(EdgeFilteringMode.PCF4);
                ssaoFilter.setEnabled(false);
                bloomFilter.setEnabled(false);
                fxaaFilter.setEnabled(true);
                fogFilter.setEnabled(false);
            }
            case ULTRA -> {
                shadowFilter.setEnabled(true);
                shadowFilter.setEdgeFilteringMode(EdgeFilteringMode.PCF8);
                ssaoFilter.setEnabled(true);
                bloomFilter.setEnabled(true);
                fxaaFilter.setEnabled(true);
                fogFilter.setEnabled(true);
            }
        }
        applyAnisotropyToScene(level.getAnisotropy());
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
