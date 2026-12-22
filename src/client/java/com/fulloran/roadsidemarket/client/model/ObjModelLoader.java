package com.fulloran.roadsidemarket.client.model;

import com.fulloran.roadsidemarket.RoadsideMarketMod;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.Transparency;
import net.fabricmc.fabric.api.client.model.loading.v1.UnbakedModelDeserializer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.dispatch.ModelState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelDebugName;
import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.geometry.UnbakedGeometry;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.sprite.TextureSlots;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.GsonHelper;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Custom Fabric 26.3 OBJ Model Loader for high-detail Blender .obj models.
 * JSON usage:
 * {
 *   "fabric:type": "roadside_market:obj",
 *   "parent": "minecraft:block/block",
 *   "obj": "roadside_market:models/obj/vending_machine.obj",
 *   "textures": {
 *     "texture": "roadside_market:block/vending_machine",
 *     "particle": "roadside_market:block/vending_machine"
 *   }
 * }
 */
public class ObjModelLoader implements UnbakedModelDeserializer {
    private static final Map<Identifier, ParsedObj> CACHE = new ConcurrentHashMap<>();

    @Override
    public UnbakedModel deserialize(JsonObject json, JsonDeserializationContext context) {
        Identifier objId = Identifier.parse(GsonHelper.getAsString(json, "obj"));
        Identifier parentId = json.has("parent") ? Identifier.parse(GsonHelper.getAsString(json, "parent")) : Identifier.parse("minecraft:block/block");
        boolean ambientOcclusion = GsonHelper.getAsBoolean(json, "ambientocclusion", true);
        int lightEmission = GsonHelper.getAsInt(json, "light_emission", 0);
        TextureSlots.Data textureSlots = json.has("textures")
                ? TextureSlots.parseTextureMap(json.getAsJsonObject("textures"))
                : TextureSlots.Data.EMPTY;

        return new ObjUnbakedModel(objId, parentId, ambientOcclusion, lightEmission, textureSlots);
    }

    private static ParsedObj loadObj(Identifier objId) {
        return CACHE.computeIfAbsent(objId, id -> {
            List<Vector3f> positions = new ArrayList<>();
            List<float[]> uvs = new ArrayList<>();
            List<int[][]> faces = new ArrayList<>();

            String resourcePath = "/assets/" + id.getNamespace() + "/" + id.getPath();
            try (InputStream stream = openObjStream(id, resourcePath)) {
                if (stream == null) {
                    RoadsideMarketMod.LOGGER.error("Missing OBJ resource: {}", id);
                    return new ParsedObj(positions, uvs, faces);
                }
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        line = line.trim();
                        if (line.isEmpty() || line.startsWith("#")) continue;
                        String[] parts = line.split("\\s+");
                        switch (parts[0]) {
                            case "v" -> {
                                if (parts.length >= 4) {
                                    positions.add(new Vector3f(
                                            Float.parseFloat(parts[1]),
                                            Float.parseFloat(parts[2]),
                                            Float.parseFloat(parts[3])
                                    ));
                                }
                            }
                            case "vt" -> {
                                if (parts.length >= 3) {
                                    uvs.add(new float[]{
                                            Float.parseFloat(parts[1]),
                                            Float.parseFloat(parts[2])
                                    });
                                }
                            }
                            case "f" -> {
                                int vertCount = parts.length - 1;
                                if (vertCount >= 3) {
                                    int[][] poly = new int[vertCount][2];
                                    for (int i = 0; i < vertCount; i++) {
                                        String[] idx = parts[i + 1].split("/");
                                        int vi = Integer.parseInt(idx[0]);
                                        poly[i][0] = vi > 0 ? vi - 1 : positions.size() + vi;
                                        if (idx.length >= 2 && !idx[1].isEmpty()) {
                                            int ti = Integer.parseInt(idx[1]);
                                            poly[i][1] = ti > 0 ? ti - 1 : uvs.size() + ti;
                                        } else {
                                            poly[i][1] = -1;
                                        }
                                    }
                                    if (vertCount <= 4) {
                                        faces.add(poly);
                                    } else {
                                        // Fan-triangulate any unexpected n-gon
                                        for (int t = 1; t < vertCount - 1; t++) {
                                            faces.add(new int[][]{poly[0], poly[t], poly[t + 1]});
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } catch (IOException e) {
                RoadsideMarketMod.LOGGER.error("Failed to load OBJ {}: {}", id, e.getMessage());
            }
            return new ParsedObj(positions, uvs, faces);
        });
    }

    private static InputStream openObjStream(Identifier id, String classpathFallback) throws IOException {
        var rm = Minecraft.getInstance().getResourceManager();
        if (rm != null) {
            var res = rm.getResource(id);
            if (res.isPresent()) {
                return res.get().open();
            }
        }
        return ObjModelLoader.class.getResourceAsStream(classpathFallback);
    }

    private record ParsedObj(List<Vector3f> positions, List<float[]> uvs, List<int[][]> faces) {
    }

    private static final class ObjUnbakedModel implements UnbakedModel {
        private final Identifier objId;
        private final Identifier parentId;
        private final boolean ambientOcclusion;
        private final TextureSlots.Data textureSlots;
        private final ObjGeometry geometry;

        ObjUnbakedModel(Identifier objId, Identifier parentId, boolean ambientOcclusion, int lightEmission, TextureSlots.Data textureSlots) {
            this.objId = objId;
            this.parentId = parentId;
            this.ambientOcclusion = ambientOcclusion;
            this.textureSlots = textureSlots;
            this.geometry = new ObjGeometry(objId, lightEmission);
        }

        @Override
        public Boolean ambientOcclusion() {
            return ambientOcclusion;
        }

        @Override
        public GuiLight guiLight() {
            return GuiLight.SIDE;
        }

        @Override
        public TextureSlots.Data textureSlots() {
            return textureSlots;
        }

        @Override
        public UnbakedGeometry geometry() {
            return geometry;
        }

        @Override
        public Identifier parent() {
            return parentId;
        }
    }

    private static final class ObjGeometry implements UnbakedGeometry {
        private final Identifier objId;
        private final int lightEmission;

        ObjGeometry(Identifier objId, int lightEmission) {
            this.objId = objId;
            this.lightEmission = lightEmission;
        }

        @Override
        public QuadCollection bake(TextureSlots slots, ModelBaker baker, ModelState modelState, ModelDebugName debugName) {
            ParsedObj obj = loadObj(objId);
            if (obj.faces().isEmpty()) {
                return QuadCollection.EMPTY;
            }

            Material.Baked bakedMat = baker.materials().resolveSlot(slots, "texture", debugName);
            TextureAtlasSprite sprite = bakedMat.sprite();
            BakedQuad.MaterialInfo matInfo = baker.interner().materialInfo(
                    BakedQuad.MaterialInfo.of(bakedMat, Transparency.NONE, -1, null, lightEmission)
            );

            // Rotate around block center (0.5, 0.5, 0.5) using blockstate ModelState transform
            Matrix4f mat = new Matrix4f()
                    .translate(0.5f, 0.5f, 0.5f)
                    .mul(modelState.transformation().getMatrix())
                    .translate(-0.5f, -0.5f, -0.5f);

            QuadCollection.Builder builder = new QuadCollection.Builder();
            Vector3f e1 = new Vector3f();
            Vector3f e2 = new Vector3f();
            Vector3f normal = new Vector3f();

            for (int[][] poly : obj.faces()) {
                int[] vIdx = new int[4];
                int[] tIdx = new int[4];
                if (poly.length == 4) {
                    for (int i = 0; i < 4; i++) {
                        vIdx[i] = poly[i][0];
                        tIdx[i] = poly[i][1];
                    }
                } else {
                    vIdx[0] = poly[0][0]; tIdx[0] = poly[0][1];
                    vIdx[1] = poly[1][0]; tIdx[1] = poly[1][1];
                    vIdx[2] = poly[2][0]; tIdx[2] = poly[2][1];
                    vIdx[3] = poly[2][0]; tIdx[3] = poly[2][1];
                }

                Vector3f[] p = new Vector3f[4];
                long[] packedUv = new long[4];
                for (int i = 0; i < 4; i++) {
                    Vector3f src = obj.positions().get(vIdx[i]);
                    p[i] = mat.transformPosition(src, new Vector3f());
                    float u = 0.5f;
                    float v = 0.5f;
                    if (tIdx[i] >= 0 && tIdx[i] < obj.uvs().size()) {
                        float[] raw = obj.uvs().get(tIdx[i]);
                        u = clamp01(raw[0]);
                        v = clamp01(1.0f - raw[1]); // Blender V=bottom -> MC atlas V=top
                    }
                    packedUv[i] = UVPair.pack(sprite.getU(u), sprite.getV(v));
                }

                p[1].sub(p[0], e1);
                p[2].sub(p[0], e2);
                e1.cross(e2, normal);
                if (normal.lengthSquared() < 1e-8f) {
                    normal.set(0f, 1f, 0f);
                } else {
                    normal.normalize();
                }
                Direction dir = Direction.getApproximateNearest(normal.x, normal.y, normal.z);

                Vector3fc ip0 = baker.interner().vector(p[0]);
                Vector3fc ip1 = baker.interner().vector(p[1]);
                Vector3fc ip2 = baker.interner().vector(p[2]);
                Vector3fc ip3 = baker.interner().vector(p[3]);

                BakedQuad quad = new BakedQuad(
                        ip0, ip1, ip2, ip3,
                        packedUv[0], packedUv[1], packedUv[2], packedUv[3],
                        dir, matInfo
                );
                builder.addUnculledFace(quad);
            }

            return builder.build();
        }

        private static float clamp01(float f) {
            if (f < 0.0f) return 0.0f;
            if (f > 1.0f) return 1.0f;
            return f;
        }
    }
}
