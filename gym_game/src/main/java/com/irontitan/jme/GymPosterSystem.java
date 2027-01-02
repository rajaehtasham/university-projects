package com.irontitan.jme;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.material.RenderState;
import com.jme3.math.ColorRGBA;
import com.jme3.math.FastMath;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue.ShadowMode;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.shape.Box;
import com.jme3.scene.shape.Quad;
import com.jme3.texture.Texture2D;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.util.List;

/**
 * Configurable wall poster system for bodybuilding legends across all four gym walls.
 * Preserves all existing legend photos, quotes, and aspect ratios while upgrading photo
 * sharpness (bicubic upscale + luminance unsharp mask), 16x anisotropic filtering,
 * satin-finish PBR photo shading (gentle lighting response without bloom washout),
 * beveled aluminum gallery frames, and clean pilaster clearance.
 */
public final class GymPosterSystem {

    public static final class PosterConfig {
        public final String id;
        public final String personalityName;
        public final String quote;
        public final String imagePath;
        public final float x;
        public final float y;
        public final float z;
        public final float rotY;
        public final float posterHeight;
        public final Color accentColor;

        public PosterConfig(String id, String personalityName, String quote, String imagePath,
                            float x, float y, float z, float rotY, float posterHeight, Color accentColor) {
            this.id = id;
            this.personalityName = personalityName;
            this.quote = quote;
            this.imagePath = imagePath;
            this.x = x;
            this.y = y;
            this.z = z;
            this.rotY = rotY;
            this.posterHeight = posterHeight;
            this.accentColor = accentColor;
        }
    }

    private GymPosterSystem() {
    }

    public static List<PosterConfig> getLegendPosters() {
        float halfW = IronTitan3DApp.GYM_WIDTH * 0.5f;
        float halfD = IronTitan3DApp.GYM_DEPTH * 0.5f;

        return List.of(
                // NORTH WALL (Weights & Main Arena)
                // Shifted 0.65m west of pilaster at X=-5.2 so "LIGHT WEIGHT BABY!" header never clips!
                new PosterConfig(
                        "RonnieColeman", "Ronnie Coleman", "LIGHT WEIGHT BABY!",
                        "Textures/Posters/ronnie_coleman.jpg",
                        -6.75f, 1.48f, -halfD + 0.04f, 0f, 1.95f, new Color(245, 175, 45)
                ),
                new PosterConfig(
                        "CBUM", "Chris Bumstead (CBUM)", "SKINNY BITCH",
                        "Textures/Posters/cbum.jfif",
                        -14.5f, 1.48f, -halfD + 0.04f, 0f, 1.95f, new Color(215, 70, 55)
                ),
                new PosterConfig(
                        "Arnold", "Arnold Schwarzenegger", "THE MIND IS THE LIMIT",
                        "Textures/Posters/arnold.jfif",
                        6.8f, 1.48f, -halfD + 0.04f, 0f, 1.95f, new Color(225, 105, 40)
                ),

                // WEST WALL (Weights & Cardio)
                new PosterConfig(
                        "SamSulek", "Sam Sulek", "CONTROL THE WEIGHT",
                        "Textures/Posters/sam sulek.jfif",
                        -halfW + 0.04f, 1.52f, -3.0f, FastMath.HALF_PI, 1.65f, new Color(75, 165, 225)
                ),
                new PosterConfig(
                        "DavidLaid", "David Laid", "STAY HUNGRY",
                        "Textures/Posters/david_laid.jfif",
                        -halfW + 0.04f, 1.48f, 8.2f, FastMath.HALF_PI, 1.90f, new Color(85, 185, 215)
                ),

                // EAST WALL (Machines & Boxing)
                new PosterConfig(
                        "KevinLevrone", "Kevin Levrone", "MIND OVER MATTER",
                        "Textures/Posters/kelvin_levrone.jfif",
                        halfW - 0.04f, 1.48f, -3.0f, -FastMath.HALF_PI, 1.80f, new Color(200, 125, 65)
                ),
                new PosterConfig(
                        "ConorMcGregor", "Conor McGregor", "PRECISION BEATS POWER",
                        "Textures/Posters/conor.jfif",
                        halfW - 0.04f, 1.48f, 8.2f, -FastMath.HALF_PI, 1.95f, new Color(220, 55, 55)
                ),

                // SOUTH WALL (Recovery & Locker Lounge)
                new PosterConfig(
                        "NoelDeyzel", "Noel Deyzel", "CONSISTENCY IS KEY",
                        "Textures/Posters/noel_deyzel.jpg",
                        -10.8f, 1.48f, halfD - 0.04f, FastMath.PI, 1.95f, new Color(95, 195, 120)
                )
        );
    }

    public static Node buildAllLegendPosters(AssetManager assetManager, Material frameMat) {
        Node postersRoot = new Node("LegendPosters");

        for (PosterConfig cfg : getLegendPosters()) {
            BufferedImage img = GymTextureGenerator.loadPosterBufferedImage(cfg.imagePath);
            if (img == null) {
                continue;
            }
            float aspect = (float) img.getWidth() / (float) Math.max(1, img.getHeight());
            float posterH = cfg.posterHeight;
            float posterW = posterH * aspect;

            // Group placed safely proud of wall & dado trim (wall rail protrudes 0.020m; poster sits +0.015m further out)
            Node group = new Node("Poster_" + cfg.id);
            float wallOutX = FastMath.sin(cfg.rotY) * 0.015f;
            float wallOutZ = FastMath.cos(cfg.rotY) * 0.015f;
            group.setLocalTranslation(cfg.x + wallOutX, cfg.y, cfg.z + wallOutZ);
            group.setLocalRotation(new Quaternion().fromAngleAxis(cfg.rotY, Vector3f.UNIT_Y));

            // Recessed architectural gallery frame: backing sits cleanly 26mm behind the photo quad (zero z-fighting!)
            float fw = posterW + 0.14f;
            float fh = posterH + 0.14f;
            Geometry backGeo = new Geometry(cfg.id + "_Back", new Box(fw * 0.5f, fh * 0.5f, 0.010f));
            backGeo.setLocalTranslation(0f, 0f, -0.012f); // Front face at z = -0.002f
            backGeo.setMaterial(frameMat);
            group.attachChild(backGeo);

            float border = 0.045f;
            addBezel(group, cfg.id + "_Top", fw, border, 0.042f, 0f, fh * 0.5f - border * 0.5f, 0.012f, frameMat);
            addBezel(group, cfg.id + "_Bot", fw, border, 0.042f, 0f, -fh * 0.5f + border * 0.5f, 0.012f, frameMat);
            addBezel(group, cfg.id + "_L", border, fh, 0.042f, -fw * 0.5f + border * 0.5f, 0f, 0.012f, frameMat);
            addBezel(group, cfg.id + "_R", border, fh, 0.042f, fw * 0.5f - border * 0.5f, 0f, 0.012f, frameMat);

            // Actual upscaled + sharpened photo (exact original proportions) with satin PBR sheen
            // + subtle self-illumination; 26mm ahead of backing + polygon offset prevents any depth flicker
            Texture2D photoTex = GymTextureGenerator.toPosterTexture(img);
            Geometry photoGeo = new Geometry(cfg.id + "_Photo", new Quad(posterW, posterH));
            photoGeo.setLocalTranslation(-posterW * 0.5f, -posterH * 0.5f, 0.024f);
            Material photoMat = new Material(assetManager, "Common/MatDefs/Light/PBRLighting.j3md");
            photoMat.setTexture("BaseColorMap", photoTex);
            photoMat.setColor("BaseColor", new ColorRGBA(0.88f, 0.88f, 0.88f, 1f));
            photoMat.setFloat("Metallic", 0.02f);
            photoMat.setFloat("Roughness", 0.34f); // Satin framed print with gentle overhead glare
            photoMat.setTexture("EmissiveMap", photoTex);
            photoMat.setColor("Emissive", new ColorRGBA(0.26f, 0.26f, 0.26f, 1f));
            photoMat.setFloat("EmissivePower", 1.0f);
            photoMat.setFloat("EmissiveIntensity", 1.0f);
            photoMat.setBoolean("UseSpecularAA", true);
            photoMat.getAdditionalRenderState().setDepthTest(true);
            photoMat.getAdditionalRenderState().setDepthWrite(true);
            photoMat.getAdditionalRenderState().setBlendMode(RenderState.BlendMode.Off);
            photoMat.getAdditionalRenderState().setPolyOffset(-1.0f, -1.0f);
            photoGeo.setMaterial(photoMat);
            photoGeo.setShadowMode(ShadowMode.Receive);
            group.attachChild(photoGeo);

            // Modern 4:1 architectural header plaque above frame (exact 4:1 ratio matches 2048x512 -> zero stretch!
            // Clamped <= 2.52m so every header clears adjacent pilasters; 4-bar bezel + recessed backing = zero z-fighting!)
            float headerW = Math.min(Math.max(posterW + 0.42f, 2.40f), 2.52f);
            float headerH = headerW * 0.25f;
            float headerCenterY = posterH * 0.5f + 0.14f + headerH * 0.5f;
            Texture2D headerTex = GymTextureGenerator.createPosterHeaderTexture(cfg.personalityName, cfg.quote, cfg.accentColor);

            float hfw = headerW + 0.08f;
            float hfh = headerH + 0.08f;
            Geometry headerBack = new Geometry(cfg.id + "_HeaderBack",
                    new Box(hfw * 0.5f, hfh * 0.5f, 0.008f));
            headerBack.setLocalTranslation(0f, headerCenterY, -0.012f); // Front face at z = -0.004f (30mm behind quad!)
            headerBack.setMaterial(frameMat);
            group.attachChild(headerBack);

            float hBorder = 0.032f;
            addBezel(group, cfg.id + "_HTop", hfw, hBorder, 0.036f, 0f, headerCenterY + hfh * 0.5f - hBorder * 0.5f, 0.010f, frameMat);
            addBezel(group, cfg.id + "_HBot", hfw, hBorder, 0.036f, 0f, headerCenterY - hfh * 0.5f + hBorder * 0.5f, 0.010f, frameMat);
            addBezel(group, cfg.id + "_HL", hBorder, hfh, 0.036f, -hfw * 0.5f + hBorder * 0.5f, headerCenterY, 0.010f, frameMat);
            addBezel(group, cfg.id + "_HR", hBorder, hfh, 0.036f, hfw * 0.5f - hBorder * 0.5f, headerCenterY, 0.010f, frameMat);

            Geometry headerGeo = new Geometry(cfg.id + "_Header", new Quad(headerW, headerH));
            headerGeo.setLocalTranslation(-headerW * 0.5f, posterH * 0.5f + 0.14f, 0.026f);
            Material headerMat = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
            headerMat.setTexture("ColorMap", headerTex);
            headerMat.setColor("Color", new ColorRGBA(0.95f, 0.95f, 0.95f, 1f));
            headerMat.getAdditionalRenderState().setDepthTest(true);
            headerMat.getAdditionalRenderState().setDepthWrite(true);
            headerMat.getAdditionalRenderState().setBlendMode(RenderState.BlendMode.Off);
            headerMat.getAdditionalRenderState().setPolyOffset(-1.0f, -1.0f);
            headerGeo.setMaterial(headerMat);
            headerGeo.setShadowMode(ShadowMode.Off);
            group.attachChild(headerGeo);

            postersRoot.attachChild(group);
        }

        return postersRoot;
    }

    private static void addBezel(Node parent, String name, float w, float h, float d,
                                 float x, float y, float z, Material mat) {
        Geometry geo = new Geometry(name, new Box(w * 0.5f, h * 0.5f, d * 0.5f));
        geo.setLocalTranslation(x, y, z);
        geo.setMaterial(mat);
        geo.setShadowMode(ShadowMode.CastAndReceive);
        parent.attachChild(geo);
    }
}
