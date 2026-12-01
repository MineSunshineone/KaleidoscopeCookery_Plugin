package ict.minesunshineone.cookery.worldgen;

import io.papermc.paper.event.server.ServerResourcesReloadedEvent;
import java.io.IOException;
import java.io.InputStream;
import java.lang.instrument.Instrumentation;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.*;
import java.util.*;
import java.util.logging.Level;
import net.momirealms.craftengine.bukkit.api.event.CraftEngineReloadEvent;
import net.momirealms.craftengine.libraries.bytebuddy.agent.ByteBuddyAgent;
import org.bukkit.Bukkit;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.server.ServerLoadEvent;
import org.bukkit.plugin.java.JavaPlugin;

/** Opt-in and cold-only. Prepare the fence at plugin load; publish kitchens only after both ready events. */
public final class VillageKitchenRuntime implements Listener,Runnable,AutoCloseable {
    private static final String ORDINARY="kaleidoscope_cookery:chest/village_chest";
    private static final String HIDDEN="kaleidoscope_cookery:chest/village_hide_chest";
    private static final int MAX_RESOURCE=2_000_000;
    private final JavaPlugin owner;
    private final Instrumentation agent;
    private final Path root,journal;
    private final VillageKitchenColdFence cold;
    private VillageKitchenActivation active;
    private boolean ceReady, serverReady, stopped;

    public VillageKitchenRuntime(JavaPlugin owner) throws IOException {
        this.owner=owner;
        root=owner.getDataFolder().toPath().resolve("village-kitchens").toAbsolutePath().normalize();
        if(!Files.isDirectory(root,LinkOption.NOFOLLOW_LINKS)||!root.toRealPath().equals(root)) throw new IOException("Village configuration folder must not be a symlink");
        journal=root.resolve("has-generated-village-kitchens.v1");
        agent=instrumentation();
        cold=new VillageKitchenColdFence(agent);
    }
    private static Instrumentation instrumentation() {
        try {return ByteBuddyAgent.getInstrumentation();}
        catch(IllegalStateException unavailable){return ByteBuddyAgent.install();}
    }
    @Override public synchronized void run(){Bukkit.getPluginManager().registerEvents(this,owner);}

    @EventHandler(priority=EventPriority.MONITOR) public synchronized void serverReady(ServerLoadEvent e) {
        if(stopped)return;
        serverReady=true;
        if(active!=null){invalidate("Bukkit reload is not safe after enabling village kitchens");return;}
        enqueue();
    }
    @EventHandler(priority=EventPriority.MONITOR) public synchronized void ceReady(CraftEngineReloadEvent e) {
        if(stopped)return;
        if(active!=null){invalidate("CraftEngine changed after village kitchens were enabled; a cold start is required");return;}
        ceReady=true;enqueue();
    }
    @EventHandler(priority=EventPriority.MONITOR) public synchronized void nativeReload(ServerResourcesReloadedEvent event) {
        if(active!=null&&!stopped) invalidate("Native datapacks changed after village kitchens were enabled; a cold start is required");
    }
    private void enqueue() {
        if(serverReady&&ceReady)Bukkit.getGlobalRegionScheduler().execute(owner,this::startReady);
    }
    private synchronized void startReady(){
        if(stopped||active!=null||!serverReady||!ceReady)return;
        try {
            byte[] manifest=required("contract.json"), profile=required("source-profile.json");
            var nativeView=new Native();
            var houses=new LinkedHashMap<String,Object>();
            for(String style:VillageKitchenPools.STYLES) houses.put(style,nativeView.pool(VillageKitchenPools.houseId(style)));
            active=VillageKitchenActivation.enable(agent,manifest,profile,nativeView::stack,houses,nativeView.processors(VillageKitchenPools.PROCESSORS),
                    nativeView.table(ORDINARY),nativeView.table(HIDDEN),()->{
                        // Record ownership before any house can be selected, and do not consume saved starts until the handlers exist.
                        remember();cold.ready(true);
                    });
            owner.getLogger().info("Village kitchens ACTIVE (5 native house pools, 46 original cookbook records; cold-only)");
        } catch(Exception|LinkageError failure) {
            cold.ready(false); stopped=true;
            owner.getLogger().log(Level.SEVERE,"Village kitchen activation rejected; no new kitchens published",failure);
            if(Files.exists(journal,LinkOption.NOFOLLOW_LINKS))Bukkit.shutdown();
        }
    }
    private byte[] required(String basename)throws IOException {
        Path path=root.resolve(basename);
        if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS))throw new IOException("Missing village cold input: "+basename);
        try(var in=Files.newInputStream(path)){return bounded(in);}
    }
    private void remember(){
        try {
            if(Files.exists(journal,LinkOption.NOFOLLOW_LINKS)){
                if(Files.isSymbolicLink(journal)||!Files.readString(journal).equals("CE16-v1\n")) throw new IOException("Unexpected village ownership journal");
            }else Files.writeString(journal,"CE16-v1\n",StandardOpenOption.CREATE_NEW,StandardOpenOption.SYNC);
        } catch(IOException failure){throw new java.io.UncheckedIOException(failure);}
    }
    private void invalidate(String reason){
        cold.ready(false);stopped=true;
        try{if(active!=null)active.stopStarting();}
        finally{owner.getLogger().severe(reason);Bukkit.shutdown();}
    }
    @Override public synchronized void close(){
        HandlerList.unregisterAll(this);
        if(stopped)return;
        stopped=true;
        if(active==null)return;
        active.stopStarting();
        // Keep the placed-block and loot handlers during final saves. Removing the plugin on a running
        // server would also remove CE registrations, so fence access and shut down rather than corrupt saved loot.
        try{
            Object server=Native.current();
            if(!Boolean.TRUE.equals(Native.call(server.getClass().getMethod("isShutdown"),server))
                    &&Boolean.TRUE.equals(Native.call(server.getClass().getMethod("isRunning"),server))) invalidate("Village kitchens do not support hot disable");
        }catch(ReflectiveOperationException error){ invalidate("Cannot prove a clean village kitchen shutdown"); }
    }

    private static byte[] bounded(InputStream in)throws IOException {
        byte[] data=in.readNBytes(MAX_RESOURCE+1);
        if(data.length>MAX_RESOURCE)throw new IOException("Oversized village resource");
        return data;
    }
    private static final class Native {
        private static final String MC="net.minecraft.";
        private final Object registry,resources,loot;
        private final Object poolReg,processorReg,lootReg;
        private final Method lookup,makeKey,location,getOrThrow,holderValue,table,stack,open;
        Native() throws ReflectiveOperationException {
            var server=current();
            registry=call(server.getClass().getMethod("registryAccess"),server);
            resources=call(server.getClass().getMethod("getResourceManager"),server);
            loot=call(server.getClass().getMethod("reloadableRegistries"),server);
            var registries=type(MC+"core.registries.Registries");
            poolReg=registries.getField("TEMPLATE_POOL").get(null);
            processorReg=registries.getField("PROCESSOR_LIST").get(null);
            lootReg=registries.getField("LOOT_TABLE").get(null);
            var key=type(MC+"resources.ResourceKey"); var id=type(MC+"resources.Identifier");
            lookup=type(MC+"core.HolderGetter$Provider").getMethod("lookupOrThrow",key);
            makeKey=key.getMethod("create",key,id);
            location=id.getMethod("parse",String.class);
            getOrThrow=type(MC+"core.HolderGetter").getMethod("getOrThrow",key);
            holderValue=type(MC+"core.Holder").getMethod("value");
            table=loot.getClass().getMethod("getLootTable",key);
            stack=type(MC+"server.packs.resources.ResourceManager").getMethod("getResourceStack",id);
            open=type(MC+"server.packs.resources.Resource").getMethod("open");
        }
        static Object current()throws ReflectiveOperationException{
            var bukkit=Bukkit.getServer();return call(bukkit.getClass().getMethod("getServer"),bukkit);
        }
        Object pool(String id)throws ReflectiveOperationException{return call(holderValue,holder(poolReg,id));}
        Object processors(String id)throws ReflectiveOperationException{return holder(processorReg,id);}
        Object table(String id)throws ReflectiveOperationException{return call(table,loot,key(lootReg,id));}
        private Object holder(Object type,String id)throws ReflectiveOperationException{return call(getOrThrow,call(lookup,registry,type),key(type,id));}
        private Object key(Object type,String id)throws ReflectiveOperationException{return call(makeKey,null,type,call(location,null,id));}
        List<byte[]> stack(String archivePath)throws IOException{
            String[] p=archivePath.split("/",3);
            try {
                var result=new ArrayList<byte[]>();
                for(Object resource:(List<?>)call(stack,resources,call(location,null,p[1]+":"+p[2])))try(var in=(InputStream)call(open,resource)){result.add(bounded(in));}
                return result;
            }catch(ReflectiveOperationException e){throw new IOException("Cannot read active namespaced village resource "+archivePath,e);}
        }
        private static Class<?> type(String name)throws ClassNotFoundException{return Class.forName(name);}
        static Object call(Method member,Object self,Object... args) throws ReflectiveOperationException {
            try {return member.invoke(self,args);}
            catch(InvocationTargetException errors){
                if(errors.getCause() instanceof RuntimeException e)throw e;
                if(errors.getCause() instanceof Error e)throw e;
                throw errors;
            }
        }
    }
}
