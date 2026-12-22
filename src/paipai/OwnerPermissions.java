package paipai;

import java.nio.file.Files;
import java.util.UUID;
import net.minecraft.class_310;
import net.fabricmc.loader.api.FabricLoader;

public final class OwnerPermissions {
    private OwnerPermissions(){}
    // Per-install opt-in, read once. Do not overwrite any saved permission settings.
    private static final boolean AUTO=Files.isRegularFile(FabricLoader.getInstance().getConfigDir()
        .resolve("carpet-aiplayer").resolve("allow-all-companion-actions.enabled"));

    public static boolean enabled(UUID owner){
        if(!AUTO)return false;
        var client=class_310.method_1551();
        if(client==null||client.method_1576()==null||client.field_1724==null)return false;
        return owner!=null&&owner.equals(client.field_1724.method_5667());
    }

    static boolean voice(){
        var client=class_310.method_1551();
        return client!=null&&client.field_1724!=null&&enabled(client.field_1724.method_5667());
    }
}
