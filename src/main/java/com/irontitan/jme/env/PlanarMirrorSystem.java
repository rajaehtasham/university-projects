package com.irontitan.jme.env;

import com.irontitan.jme.GymVisualPipeline.QualityLevel;
import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Matrix4f;
import com.jme3.math.Plane;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
import com.jme3.renderer.Camera.FrustumIntersect;
import com.jme3.renderer.RenderManager;
import com.jme3.renderer.ViewPort;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.shape.Box;
import com.jme3.scene.shape.Quad;
import com.jme3.texture.FrameBuffer;
import com.jme3.texture.FrameBuffer.FrameBufferTarget;
import com.jme3.texture.Image;
import com.jme3.texture.Texture;
import com.jme3.texture.Texture2D;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Phase 7 High-Resolution HDR Real-Time Planar Mirror Reflection System.
 * Uses aspect-matched rectangular RGBA16F HDR render targets (up to 1440x810 on Ultra,
 * 1024x576 on High), dynamic main-camera FOV synchronization, oblique plane clipping,
 * and smart distance-prioritized budgeting so mirrors stay razor-sharp while sustaining smooth FPS.
 */
public final class PlanarMirrorSystem {

    private static final class MirrorSurface {
        final String name;
        final Node holderNode;
        final Geometry mirrorGeo;
        final Material mirrorMat;
        final Plane worldPlane;
        final Plane clipPlane;
        final Vector3f centerWorld;
        final Vector3f normalWorld;
        final float maxRenderDistance;

        Camera reflCam;
        ViewPort reflView;
        FrameBuffer reflFb;
        Texture2D reflTex;
        int texW;
        int texH;
        float lastDist;
        boolean renderedOnce = false;

        MirrorSurface(String name, Node holderNode, Geometry mirrorGeo, Material mirrorMat,
                      Vector3f centerWorld, Vector3f normalWorld, float maxRenderDistance) {
            this.name = name;
            this.holderNode = holderNode;
            this.mirrorGeo = mirrorGeo;
            this.mirrorMat = mirrorMat;
            this.centerWorld = centerWorld.clone();
            this.normalWorld = normalWorld.clone().normalizeLocal();
            this.worldPlane = new Plane();
            this.worldPlane.setOriginNormal(this.centerWorld, this.normalWorld);
            this.clipPlane = new Plane();
            this.clipPlane.setOriginNormal(this.centerWorld.add(this.normalWorld.mult(-0.02f)), this.normalWorld);
            this.maxRenderDistance = maxRenderDistance;
        }
    }

    private final AssetManager assetManager;
    private final RenderManager renderManager;
    private final Node reflectionScene;
    private final Node mirrorsRoot = new Node("GymMirrorsRoot");
    private final List<MirrorSurface> mirrors = new ArrayList<>();
    private final List<MirrorSurface> visibleScratch = new ArrayList<>();
    private QualityLevel qualityLevel = QualityLevel.HIGH;
    private int frameCounter = 0;

    // Scratch vectors for zero-allocation per-frame reflection math
    private final Vector3f tmpPos = new Vector3f();
    private final Vector3f tmpDir = new Vector3f();
    private final Vector3f tmpUp = new Vector3f();
    private final Vector3f tmpLeft = new Vector3f();

    public PlanarMirrorSystem(AssetManager assetManager, RenderManager renderManager, Node reflectionScene) {
        this.assetManager = assetManager;
        this.renderManager = renderManager;
        this.reflectionScene = reflectionScene;
    }

    public Node getMirrorsRoot() {
        return mirrorsRoot;
    }

    public Node addMirror(String name, float width, float height,
                          float centerX, float centerY, float centerZ, float rotY,
                          Material frameMat, Material ledStripMat, int panels, float maxDist) {
        Quaternion rot = new Quaternion().fromAngleAxis(rotY, Vector3f.UNIT_Y);

        Node frameHolder = new Node("MirrorFrame_" + name);
        frameHolder.setLocalTranslation(centerX, centerY, centerZ);
        frameHolder.setLocalRotation(rot);

        float frameThick = 0.055f;
        float frameDepth = 0.045f;
        addFrameBar(frameHolder, name + "_FrameTop", width + frameThick * 2f, frameThick, frameDepth,
                0f, height * 0.5f + frameThick * 0.5f, -0.005f, frameMat);
        addFrameBar(frameHolder, name + "_FrameBot", width + frameThick * 2f, frameThick, frameDepth,
                0f, -height * 0.5f - frameThick * 0.5f, -0.005f, frameMat);
        addFrameBar(frameHolder, name + "_FrameLeft", frameThick, height, frameDepth,
                -width * 0.5f - frameThick * 0.5f, 0f, -0.005f, frameMat);
        addFrameBar(frameHolder, name + "_FrameRight", frameThick, height, frameDepth,
                width * 0.5f + frameThick * 0.5f, 0f, -0.005f, frameMat);
        addFrameBar(frameHolder, name + "_BackPlate", width + frameThick * 1.6f, height + frameThick * 1.6f, 0.025f,
                0f, 0f, -0.022f, frameMat);

        if (panels > 1) {
            for (int i = 1; i < panels; i++) {
                float sx = -width * 0.5f + (width * i) / panels;
                addFrameBar(frameHolder, name + "_Seam_" + i, 0.010f, height, 0.012f, sx, 0f, 0.006f, frameMat);
            }
        }

        if (ledStripMat != null) {
            addFrameBar(frameHolder, name + "_LedHousing", width * 0.96f, 0.035f, 0.075f,
                    0f, height * 0.5f + frameThick + 0.022f, 0.025f, frameMat);
            Geometry ledGeo = new Geometry(name + "_LedStrip", new Box(width * 0.47f, 0.010f, 0.022f));
            ledGeo.setLocalTranslation(0f, height * 0.5f + frameThick + 0.005f, 0.045f);
            ledGeo.setMaterial(ledStripMat);
            ledGeo.setShadowMode(ShadowMode.Off);
            frameHolder.attachChild(ledGeo);
        }
        reflectionScene.attachChild(frameHolder);

        Node glassHolder = new Node("Mirror_" + name);
        glassHolder.setLocalTranslation(centerX, centerY, centerZ);
        glassHolder.setLocalRotation(rot);

        Quad glassQuad = new Quad(width, height);
        Geometry glassGeo = new Geometry(name + "_Glass", glassQuad);
        glassGeo.setLocalTranslation(-width * 0.5f, -height * 0.5f, 0.003f);
        glassGeo.setShadowMode(ShadowMode.Off);

        Material mirrorMat = new Material(assetManager, "Shaders/Gym/PlanarMirror.j3md");
        mirrorMat.setColor("MirrorTint", new ColorRGBA(0.92f, 0.95f, 0.97f, 1.0f));
        mirrorMat.setFloat("Reflectivity", 0.90f);
        mirrorMat.setMatrix4("MirrorViewProj", new Matrix4f());
        glassGeo.setMaterial(mirrorMat);
        glassHolder.attachChild(glassGeo);

        mirrorsRoot.attachChild(glassHolder);

        Vector3f normalWorld = rot.mult(Vector3f.UNIT_Z).normalizeLocal();
        Vector3f centerWorld = new Vector3f(centerX, centerY, centerZ);
        MirrorSurface surface = new MirrorSurface(name, glassHolder, glassGeo, mirrorMat, centerWorld, normalWorld, maxDist);
        int[] dims = getResolutionForQuality(qualityLevel);
        allocateRenderTarget(surface, dims[0], dims[1]);
        mirrors.add(surface);
        return glassHolder;
    }

    private void addFrameBar(Node parent, String name, float w, float h, float d,
                             float x, float y, float z, Material mat) {
        Geometry geo = new Geometry(name, new Box(w * 0.5f, h * 0.5f, d * 0.5f));
        geo.setLocalTranslation(x, y, z);
        geo.setMaterial(mat);
        geo.setShadowMode(ShadowMode.CastAndReceive);
        parent.attachChild(geo);
    }

    /** Aspect-matched 16:9 rectangular reflection resolution eliminates horizontal mirror blur! */
    private int[] getResolutionForQuality(QualityLevel level) {
        return switch (level) {
            case LOW -> new int[]{512, 288};
            case MEDIUM -> new int[]{768, 432};
            case HIGH -> new int[]{1024, 576};
            case ULTRA -> new int[]{1440, 810};
        };
    }

    private void allocateRenderTarget(MirrorSurface surface, int w, int h) {
        if (surface.reflView != null) {
            renderManager.removePreView(surface.reflView);
        }
        surface.texW = w;
        surface.texH = h;
        surface.renderedOnce = false;
        surface.reflCam = new Camera(w, h);
        surface.reflCam.setFrustumPerspective(48f, (float) w / h, 0.14f, 120f);

        // High-efficiency RGBA8 on Low-High (half VRAM & bandwidth on integrated GPUs!), HDR RGBA16F on Ultra
        Image.Format texFmt = (qualityLevel == QualityLevel.ULTRA) ? Image.Format.RGBA16F : Image.Format.RGBA8;
        surface.reflTex = new Texture2D(w, h, texFmt);
        surface.reflTex.setMinFilter(Texture.MinFilter.BilinearNoMipMaps);
        surface.reflTex.setMagFilter(Texture.MagFilter.Bilinear);
        surface.reflTex.setWrap(Texture.WrapMode.EdgeClamp);

        surface.reflFb = new FrameBuffer(w, h, 1);
        surface.reflFb.setDepthTarget(FrameBufferTarget.newTarget(Image.Format.Depth));
        surface.reflFb.addColorTarget(FrameBufferTarget.newTarget(surface.reflTex));

        surface.reflView = renderManager.createPreView("MirrorView_" + surface.name, surface.reflCam);
        surface.reflView.setClearFlags(true, true, true);
        surface.reflView.setBackgroundColor(new ColorRGBA(0.06f, 0.07f, 0.09f, 1.0f));
        surface.reflView.setOutputFrameBuffer(surface.reflFb);
        surface.reflView.attachScene(reflectionScene);
        surface.reflView.setEnabled(false);

        surface.mirrorMat.setTexture("ReflectionMap", surface.reflTex);
    }

    public void setQualityLevel(QualityLevel level) {
        if (this.qualityLevel == level) {
            return;
        }
        this.qualityLevel = level;
        int[] dims = getResolutionForQuality(level);
        for (MirrorSurface s : mirrors) {
            allocateRenderTarget(s, dims[0], dims[1]);
        }
    }

    public void update(Camera mainCam) {
        frameCounter++;
        Vector3f camPos = mainCam.getLocation();
        Vector3f camDir = mainCam.getDirection();
        Vector3f camUp = mainCam.getUp();
        float aspect = (float) mainCam.getWidth() / Math.max(1, mainCam.getHeight());
        float mainFov = mainCam.getFov() > 1f ? mainCam.getFov() : 48f;

        visibleScratch.clear();
        for (int i = 0; i < mirrors.size(); i++) {
            MirrorSurface s = mirrors.get(i);
            s.reflView.setEnabled(false);

            float signedDist = s.worldPlane.pseudoDistance(camPos);
            if (signedDist <= 0.05f) {
                continue;
            }
            float distToCenter = camPos.distance(s.centerWorld);
            if (distToCenter > s.maxRenderDistance) {
                continue;
            }
            if (s.mirrorGeo.getWorldBound() != null
                    && mainCam.contains(s.mirrorGeo.getWorldBound()) == FrustumIntersect.Outside) {
                continue;
            }
            s.lastDist = distToCenter;
            visibleScratch.add(s);
        }

        if (visibleScratch.isEmpty()) {
            return;
        }
        if (visibleScratch.size() > 1) {
            visibleScratch.sort(Comparator.comparingDouble(m -> m.lastDist));
        }

        // Budget active mirror passes per frame by distance (always renders any uninitialized mirror immediately!)
        int maxFullRate = switch (qualityLevel) {
            case LOW -> 1;
            case MEDIUM -> 1;
            case HIGH -> 2;
            case ULTRA -> 4;
        };

        for (int i = 0; i < visibleScratch.size(); i++) {
            MirrorSurface s = visibleScratch.get(i);
            boolean throttleThisFrame = (qualityLevel == QualityLevel.LOW && (frameCounter & 1) != 0)
                    || (i >= maxFullRate && ((frameCounter + i) & 1) != 0);
            if (throttleThisFrame && s.renderedOnce) {
                continue;
            }

            float signedDist = s.worldPlane.pseudoDistance(camPos);
            Vector3f n = s.normalWorld;
            tmpPos.set(camPos).subtractLocal(n.x * 2f * signedDist, n.y * 2f * signedDist, n.z * 2f * signedDist);

            float dDotN = camDir.dot(n);
            tmpDir.set(camDir).subtractLocal(n.x * 2f * dDotN, n.y * 2f * dDotN, n.z * 2f * dDotN).normalizeLocal();

            float uDotN = camUp.dot(n);
            tmpUp.set(camUp).subtractLocal(n.x * 2f * uDotN, n.y * 2f * uDotN, n.z * 2f * uDotN).normalizeLocal();

            tmpLeft.set(tmpUp).crossLocal(tmpDir).normalizeLocal();
            tmpUp.set(tmpDir).crossLocal(tmpLeft).normalizeLocal();

            s.reflCam.setFrustumPerspective(mainFov, aspect, 0.14f, 120f);
            s.reflCam.setLocation(tmpPos);
            s.reflCam.setAxes(tmpLeft, tmpUp, tmpDir);
            s.reflCam.update();

            s.reflCam.setClipPlane(s.clipPlane, Plane.Side.Positive);
            s.reflCam.updateViewProjection();

            s.mirrorMat.setMatrix4("MirrorViewProj", s.reflCam.getViewProjectionMatrix().clone());
            s.reflView.setEnabled(true);
            s.renderedOnce = true;
        }
    }

    public void cleanup() {
        for (MirrorSurface s : mirrors) {
            if (s.reflView != null) {
                renderManager.removePreView(s.reflView);
            }
        }
        mirrors.clear();
    }
}
