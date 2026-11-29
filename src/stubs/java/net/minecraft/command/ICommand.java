package net.minecraft.command;

import java.util.List;

public interface ICommand extends Comparable {
    String func_71517_b();
    String func_71518_a(ICommandSender sender);
    List func_71514_a();
    void func_71515_b(ICommandSender sender, String[] args);
    boolean func_71519_b(ICommandSender sender);
}
