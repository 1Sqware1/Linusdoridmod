package net.minecraftforge.fml.common.gameevent;
public class TickEvent { public enum Phase{START,END} public final Phase phase=null;
  public static class RenderTickEvent extends TickEvent {} }
