package com.dwinovo.numen.api.platform;

import com.dwinovo.numen.api.platform.services.IPlatformHelper;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.Person;

/** Local adapter for two logical resource roots within one Fabric mod. */
public final class FabricPlatformHelper implements IPlatformHelper {
    private static final FabricLoader LOADER=FabricLoader.getInstance();
    private static boolean bundled(String id){
        return "numen".equals(id) || "numen_minecraft".equals(id);
    }
    private static Optional<ModContainer> container(String id){
        return LOADER.getModContainer(bundled(id)?"aiplayer":id);
    }
    public String getPlatformName(){return "Fabric";}
    public Path getConfigDir(){return LOADER.getConfigDir();}
    public boolean isModLoaded(String id){return bundled(id)||LOADER.isModLoaded(id);}
    public boolean isDevelopmentEnvironment(){return LOADER.isDevelopmentEnvironment();}
    public String modVersion(String id){
        if(bundled(id))return "0.1.7-beta";
        return container(id).map(m->m.getMetadata().getVersion().getFriendlyString()).orElse(null);
    }
    public String modName(String id){
        return container(id).map(m->m.getMetadata().getName()).orElse(null);
    }
    public List<String> modAuthors(String id){
        return container(id).map(m->m.getMetadata().getAuthors().stream().map(Person::getName).toList()).orElse(List.of());
    }
    public Path modResource(String id,String path){
        boolean content="numen_minecraft".equals(id)&&(path.equals("numen")||path.startsWith("numen/"));
        return container(id).flatMap(m->m.findPath(content?"bundled-minecraft/"+path:path)).orElse(null);
    }
}
