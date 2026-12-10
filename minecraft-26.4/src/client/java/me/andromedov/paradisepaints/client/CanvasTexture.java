package me.andromedov.paradisepaints.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

/** 26.4 texture API adapter; drawing and palette data stay shared with the other clients. */
public final class CanvasTexture implements AutoCloseable {
    private static final AtomicLong IDS=new AtomicLong();
    private final Minecraft minecraft;
    private final Identifier location;
    private final NativeImage image;
    private final TextureResources texture;
    private boolean closed;

    public CanvasTexture(Minecraft minecraft,byte[] pixels,int[] palette) {
        this.minecraft=minecraft;
        location=Identifier.fromNamespaceAndPath("paradisepaints","canvas/"+IDS.incrementAndGet());
        image=new NativeImage(128,128,true);
        try {
            writePixels(pixels,palette);
            texture=TextureResources.from2dImage(()->"ParadisePaints canvas",image);
            try {
                minecraft.getTextureManager().registerProvider(location,new ExternalTextureProvider(texture));
            } catch(RuntimeException | Error failure) {
                texture.close();
                throw failure;
            }
        } catch(RuntimeException | Error failure) {
            image.close();
            throw failure;
        }
    }

    public void update(byte[] pixels,int[] palette) {
        writePixels(pixels,palette);
        image.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(),texture.texture());
    }

    private void writePixels(byte[] pixels,int[] palette) {
        if(closed || pixels.length!=16384 || palette.length!=256) throw new IllegalArgumentException("Canvas texture data");
        for(int index=0;index<pixels.length;index++) {
            int color=Byte.toUnsignedInt(pixels[index]);
            image.setPixelABGR(index%128,index/128,color<4?0:abgr(palette[color]));
        }
    }

    public void draw(GuiGraphicsExtractor graphics,int x,int y,int width,int height) {
        graphics.blit(GuiPipeline.TEXTURED,location,x,y,0,0,width,height,128,128,128,128);
    }

    private static int abgr(int argb) {
        return argb&0xff00ff00 | (argb&0x00ff0000)>>>16 | (argb&0x000000ff)<<16;
    }

    @Override public void close() {
        if(closed) return;
        closed=true;
        try {
            minecraft.getTextureManager().release(location);
        } finally {
            // ExternalTextureProvider does not own or release the GPU resources.
            try { texture.close(); }
            finally { image.close(); }
        }
    }
}
