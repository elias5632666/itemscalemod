package de.itemsize.mixin;

import de.itemsize.ScaleHolder;
import net.minecraft.client.render.entity.state.ItemEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ItemEntityRenderState.class)
public class ItemEntityRenderStateMixin implements ScaleHolder {
    @Unique private float itemsize$scale = 1.0f;
    @Unique private boolean itemsize$marker;
    @Unique private int itemsize$color;
    @Override public int itemsize$getColor() { return itemsize$color; }
    @Override public void itemsize$setColor(int color) { itemsize$color = color; }
    @Override public boolean itemsize$hasMarker() { return itemsize$marker; }
    @Override public void itemsize$setMarker(boolean marker) { itemsize$marker = marker; }

    @Override public float itemsize$getScale() { return itemsize$scale; }
    @Override public void itemsize$setScale(float scale) { itemsize$scale = scale; }
}
