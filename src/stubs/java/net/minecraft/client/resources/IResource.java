package net.minecraft.client.resources;

import net.minecraft.client.resources.data.IMetadataSection;
import java.io.InputStream;

public interface IResource {
    InputStream func_110527_b();
    boolean func_110528_c();
    IMetadataSection func_110526_a(String sectionName);
}
