package dev.empyrean.trial.compat.fabric.api.client.rendering.v1;

import dev.empyrean.trial.compat.fabric.api.event.Event;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;

public interface HudRenderCallback {
    Event<HudRenderCallback> EVENT = new Event<>();
    void onHudRender(DrawContext context, RenderTickCounter counter);
}
