package net.minecraftforge.client.event;
import net.minecraft.client.gui.GuiScreen;
public class GuiScreenEvent extends net.minecraftforge.fml.common.eventhandler.Event {
  public final GuiScreen gui = null;
  public static class InitGuiEvent extends GuiScreenEvent { public java.util.List buttonList;
    public static class Post extends InitGuiEvent {} }
  public static class DrawScreenEvent extends GuiScreenEvent { public final int mouseX = 0; public final int mouseY = 0;
    public static class Pre extends DrawScreenEvent {} }
}
