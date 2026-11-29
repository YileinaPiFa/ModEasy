package net.minecraft.command;

import java.util.Collections;
import java.util.List;

public abstract class CommandBase implements ICommand {
    public List func_71514_a() { return Collections.emptyList(); }
    public boolean func_71519_b(ICommandSender sender) { return true; }
    public int compareTo(Object o) { return 0; }
}
