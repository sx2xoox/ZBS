package zbs.client;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** 총구 화염. 총마다 총구 자리에 놓인 모델이 따로 있다. */
public final class MuzzleFlash {

    private static final int FULL_BRIGHT = 0xF000F0;
    private static final ItemStackRenderState STATE = new ItemStackRenderState();

    private MuzzleFlash() {
    }

    public static void submit(String gun, PoseStack pose, SubmitNodeCollector collector) {
        Minecraft minecraft = Minecraft.getInstance();
        ItemStack stack = new ItemStack(Items.IRON_NUGGET);
        stack.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath("zbs", gun + "_flash"));
        minecraft.getItemModelResolver().updateForTopItem(STATE, stack, ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,
                minecraft.level, minecraft.player, 0);
        STATE.submit(pose, collector, FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0);
    }
}
