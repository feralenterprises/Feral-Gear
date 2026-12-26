package com.feralenterprises.feralgear;

import javax.imageio.ImageIO;
import net.runelite.client.RuneLite;
import net.runelite.client.externalplugins.ExternalPluginManager;
import net.runelite.client.plugins.PluginDescriptor;

/** Local playtest entry point. This class is excluded from the plugin JAR. */
public final class GearLauncher
{
    @SuppressWarnings("unchecked")
    public static void main(String[] args) throws Exception
    {
        PluginDescriptor info = FeralGearPlugin.class.getAnnotation(PluginDescriptor.class);
        if (info == null || !"feral-gear".equals(info.internalName()) || !"Feral Gear".equals(info.name()))
            throw new IllegalStateException("Unexpected Feral Gear descriptor");
        if (ImageIO.read(FeralGearPlugin.class.getResource("/feralgear/icon.png")) == null)
            throw new IllegalStateException("Unreadable sidebar icon");
        ExternalPluginManager.loadBuiltin(FeralGearPlugin.class);
        if (args.length == 1 && "--check".equals(args[0]))
        {
            System.out.println("PASS solo Feral Gear descriptor, icon and registration");
            return;
        }
        if (args.length > 0) throw new IllegalArgumentException("Unexpected arguments");
        RuneLite.main(new String[]{"--developer-mode", "--disable-telemetry"});
    }
}
