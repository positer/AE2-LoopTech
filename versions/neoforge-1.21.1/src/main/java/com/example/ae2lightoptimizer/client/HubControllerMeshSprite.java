package com.example.ae2lightoptimizer.client;

import com.mojang.serialization.MapCodec;
import net.minecraft.client.renderer.texture.atlas.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import java.awt.image.BufferedImage;
import java.io.*;
import javax.imageio.ImageIO;

/** Recolors the installed AE2's real controller alpha mesh, without embedding or
 * redistributing the upstream PNG. Native frame metadata/UVs, resource-pack overrides
 * and transparency survive. No world light tick, block tint, or per-member render hooks. */
public final class HubControllerMeshSprite implements SpriteSource {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("ae2lpt", "block/integration_hub/native_controller_mesh");
    public static final MapCodec<HubControllerMeshSprite> CODEC = MapCodec.unit(HubControllerMeshSprite::new);
    public static final SpriteSourceType TYPE = new SpriteSourceType(CODEC);
    public static void register(net.neoforged.neoforge.client.event.RegisterSpriteSourceTypesEvent event) {
        event.register(ResourceLocation.fromNamespaceAndPath("ae2lpt", "hub_native_controller_mesh"), TYPE);
    }
    @Override public SpriteSourceType type() { return TYPE; }
    private static final ResourceLocation SOURCE=ResourceLocation.fromNamespaceAndPath("ae2","textures/block/controller_lights.png");
    public static volatile String sourcePack="";
    public static volatile int sourceWidth,sourceHeight,opaquePerSheet;
    @Override public void run(ResourceManager manager, Output output){
        var original=manager.getResource(SOURCE).orElseThrow();
        output.add(ID, loader -> {
            try(var input=original.open();var bytes=new ByteArrayOutputStream()){
                var src=ImageIO.read(input);
                if(src==null)throw new IOException("Cannot decode "+SOURCE);
                int w=src.getWidth(),h=src.getHeight(),count=Math.max(1,h/w),nonzero=0;
                var result=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
                for(int y=0;y<h;y++){
                    int phase=y/w;
                    double pulse=0.5+0.5*Math.cos((phase+count/2.0)*2*Math.PI/count);
                    for(int x=0;x<w;x++){
                        int pixel=src.getRGB(x,y),alpha=pixel>>>24;if(alpha!=0)nonzero++;
                        int relief=((pixel>>16&255)+(pixel>>8&255)+(pixel&255))>>7;
                        int gray=146+(int)Math.round(105*pulse)+Math.min(4,relief);
                        result.setRGB(x,y,alpha<<24|gray<<16|gray<<8|gray);
                    }
                }
                ImageIO.write(result,"png",bytes);byte[] packed=bytes.toByteArray();
                sourceWidth=w;sourceHeight=h;opaquePerSheet=nonzero;sourcePack=original.sourcePackId();
                return loader.loadSprite(ID,new Resource(original.source(),()->new ByteArrayInputStream(packed),original::metadata));
            }catch(IOException e){throw new UncheckedIOException("Cannot adapt original AE2 controller lights",e);}
        });
    }
}
