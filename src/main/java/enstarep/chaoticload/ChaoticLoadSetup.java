package enstarep.chaoticload;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.fabricmc.loader.impl.discovery.ModResolutionException;
import net.fabricmc.loader.impl.util.log.Log;
import net.fabricmc.loader.impl.util.log.LogCategory;
import net.fabricmc.loader.impl.game.GameProvider;
import net.fabricmc.loader.impl.FabricLoaderImpl;
import net.fabricmc.loader.impl.launch.knot.Knot;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.nio.file.*;
import java.io.*;
import java.util.zip.*;
import java.util.Map;


public class ChaoticLoadSetup{

    private volatile List<Path> mods = new ArrayList<>();

    CountDownLatch finder_latch = new CountDownLatch(EntryPoint.paths.size());

    private final AtomicBoolean frozen = new AtomicBoolean(false);

    private static final ConcurrentLinkedDeque<Path> unparsed_mods = new ConcurrentLinkedDeque<>();

    private static final ConcurrentLinkedDeque<ModCandidateImpl> unloaded_mods = new ConcurrentLinkedDeque<>();

    public static final ConcurrentHashMap<String, ModCandidateImpl> all_mods = new ConcurrentHashMap<>();

    public static final List<ModCandidateImpl> mods_list = new ArrayList<>();

    public final class ModMetadataJson {
        public int schema_version;
        public String id;
        public String version;
        public String name;
        public String description;
        public String license;
        public String icon;
        public String environment; // "client" / "server" / "*"
        public String access_widener;
        public Map<String, String> contact;

        public List<JsonElement> authors; // String or {name, contact}
        public Map<String, JsonElement> entrypoints; // value: String or List<String|Object>
        public List<JsonElement> mixins; // String or {config, environment}
        public Map<String, JsonElement> depends; // value: String or String[]
        public Map<String, JsonElement> recommends;
        public Map<String, JsonElement> suggests;
        public Map<String, JsonElement> conflicts;
        public Map<String, JsonElement> breaks;
        public JsonObject custom;
        public List<String> jars;

        private static final Gson GSON = new Gson();

        public static ModMetadataJson read_from_jar(Path path) throws IOException {
            try (ZipFile zip = new ZipFile(path.toFile())) {
            var entry = zip.getEntry("fabric.mod.json");
            if (entry == null) {
                String error_msg = "No found fabric.mod.json in " + path;
                SetErrorMessage.set_info(error_msg);
                throw new IOException(error_msg);
            }
            try (Reader r = new InputStreamReader(zip.getInputStream(entry), StandardCharsets.UTF_8)) { return GSON.fromJson(r, ModMetadataJson.class); }
            }
        }
    }

    private class FinderRunnable implements Runnable{

        private final Path path;

        private static boolean has_zip_magic(Path p) throws IOException {
            byte[] m = new byte[4];
            try (InputStream in = Files.newInputStream(p)) { if (in.readNBytes(m, 0, 4) < 4) { return false; } }
            return m[0] == 'P' && m[1] == 'K' && ((m[2] == 3 && m[3] == 4) || (m[2] == 5 && m[3] == 6) || (m[2] == 7 && m[3] == 8));
        }

        private static boolean is_possible_target(Path p) {
            try {
                if (p == null || !has_zip_magic(p)) { return false; }

                try (ZipFile zip = new ZipFile(p.toFile())) {

                    ZipEntry manifest = zip.getEntry("META-INF/MANIFEST.MF");

                    ZipEntry fabric = zip.getEntry("fabric.mod.json");

                    return (manifest != null && !manifest.isDirectory()) && (fabric != null && !fabric.isDirectory());

                }
            }
            catch (IOException | IllegalArgumentException e) {
                Log.error(LogCategory.GENERAL, MessageFormat.format("[ChaoticLoad] An error occurred in thread {0}: {1} during checking whether the following target is a valid mod: {2}", Thread.currentThread().getName(), e.getClass().getSimpleName(), p.toString()), e);
                return false;
            }
        }

        public FinderRunnable(Path path){ this.path = path; }

        @Override
        public void run(){
            try (Stream<Path> stream = Files.list(path)) { stream.filter(Files::isRegularFile).filter(is_possible_target).forEach(unparsed_mods::offerLast); }
            catch (IOException e) {
                String error_message = MessageFormat.format("[ChaoticLoad] An error occurred in thread {0}: {1} during finding in the following directory: {2}", Thread.currentThread().getName(), e.getClass().getSimpleName(), path.toString());
                Log.error(LogCategory.GENERAL, error_message);
                e.printStackTrace();
                // [TODO: can't throw ModResolutionException in other thread] Now we're in setup method, so we need to let the error bubble up. "Entice" Fabric to create the gui
                throw new ModResolutionException(error_message);
            }
            finally { finder_latch.countDown(); }
        }
    }

    private class Finder{
        private final FinderRunnable run;
        private final Thread thread;

        public Finder(Path path, String name){
            run = new FinderRunnable(path);
            thread = new Thread(run, name);
            thread.start();
        }
    }

    private class ParserRunnable implements Runnable{

        @Override
        public void run(){
            while (true) {
                Path p = unparsed_mods.pollFirst();
                if (p != null) {
                    // ...
                }
                else {
                    if (frozen.get()) {
                        if (unparsed_mods.pollFirst() == null) { break; }
                        continue;
                    }
                    LockSupport.park(this);
                }
            }
            return;
        }
    }

    private class Parser{}

    private class Solver{}

    private static void collection_builtin_candidate(){

        ModMetadata chaos_metadata = new BuiltinModMetadata.Builder(ChaoticLoadInit.id, ChaoticLoadInit.version)
                                                                    .setName(ChaoticLoadInit.name)
                                                                    .setDescription("A Fabric tool that optimize loading")
                                                                    .addAuthor("enstarep", Map.of("email", "enstarep@rncyk.org"))
                                                                    .setContact(new ContactInformationImpl(Map.of("homepage", "https://rncyk.org/docs/chaoticload",
                                                                                                                "issues", "https://github.com/enstarep/ChaoticLoad/issues",
                                                                                                                "sources",  "https://github.com/enstarep/ChaoticLoad")))
                                                                    .addLicense("MIT")
                                                                    .build();
        ModCandidateImpl chaos_candidate = ChaoticLoadInit.mci_create_builtin(new GameProvider.BuiltinMod(null, chaos_metadata), ChaoticLoadInit.version_or, ChaoticLoadInit.dep_or);

        ModMetadataJson fab_metadata = ModMetadataJson.read_from_jar(Paths.get(Knot.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toAbsolutePath().normalize());

        // ...
    }

    @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class) public static boolean empty_method(@Advice.AllArguments Object[] args){ return true; }

    @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class)
    public static boolean enter(@Advice.FieldValue("entrypointStorage") EntrypointStorage ep_storage) throws ModResolutionException {

        ModMetadata chaos_metadata = new BuiltinModMetadata.Builder(ChaoticLoadInit.id, ChaoticLoadInit.version)
                                                                    .setName(ChaoticLoadInit.name)
                                                                    .setDescription("A Fabric tool that optimize loading")
                                                                    .addAuthor("enstarep", Map.of("email", "enstarep@rncyk.org"))
                                                                    .setContact(new ContactInformationImpl(Map.of("homepage", "https://rncyk.org/docs/chaoticload",
                                                                                                                "issues", "https://github.com/enstarep/ChaoticLoad/issues",
                                                                                                                "sources",  "https://github.com/enstarep/ChaoticLoad")))
                                                                    .addLicense("MIT")
                                                                    .build();
        ModCandidateImpl chaos_candidate = ChaoticLoadInit.mci_create_builtin(new GameProvider.BuiltinMod(null, chaos_metadata), ChaoticLoadInit.version_or, ChaoticLoadInit.dep_or);

        ModMetadata chaos_metadata = new BuiltinModMetadata.Builder(FabricLoaderImpl.MOD_ID, FabricLoaderImpl.VERSION)
                                                                    .setName(ChaoticLoadInit.name)
                                                                    .setDescription("The base mod loader.")
                                                                    .addAuthor("FabricMC", Map.of())
                                                                    .setContact(new ContactInformationImpl(Map.of("homepage", "https://fabricmc.net",
                                                                                                                "irc", "ircs://irc.esper.net:6697/fabric",
                                                                                                                "issues", "https://github.com/FabricMC/fabric-loader/issues",
                                                                                                                "sources",  "https://github.com/enstarep/ChaoticLoad")))
                                                                    .addLicense("MIT")
                                                                    .build();
        ModCandidateImpl chaos_candidate = ChaoticLoadInit.mci_create_builtin(new GameProvider.BuiltinMod(null, chaos_metadata), ChaoticLoadInit.version_or, ChaoticLoadInit.dep_or);


        mods_map.put(ChaoticLoadInit.id, chaos_candidate);
        mods_list.add(chaos_candidate);


        for (int i = 0; i < EntryPoint.paths.size(); i++) { new Finder(EntryPoint.paths.get(i), "Finder-" + i); }

        Thread monitor = new Thread(() -> {
            try {
                boolean all_done = finder_latch.await(EntryPoint.finderthreads_timeout, TimeUnit.SECONDS);
                if (all_done) { frozen.set(true); }
                else {
                    Log.error(LogCategory.GENERAL, MessageFormat.format("[ChaoticLoad] Finder threads exceeded the timeout of {0} seconds, {1} threads remain. The cause could be a very large file or an internal error. If the file is legitimately large, consider increasing finder_timeout", EntryPoint.finder_timeout, finder_latch.getCount()));
                }
            } catch (InterruptedException e) {
                Log.warn(LogCategory.GENERAL, MessageFormat.format("[ChaoticLoad] An error occurred in thread {0}: {1}", Thread.currentThread().getName(), e.getClass().getSimpleName(), e));
                Thread.currentThread().interrupt();
            }
        }, "monitor");
        monitor.setDaemon(true);
        monitor.start();



        return true;
    }
}