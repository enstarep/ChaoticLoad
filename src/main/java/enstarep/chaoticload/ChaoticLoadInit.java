package enstarep.chaoticload;

import com.google.gson.Gson;
import com.google.gson.JsonParser;

import net.bytebuddy.implementation.bind.annotation.FieldValue;
import net.bytebuddy.implementation.bind.annotation.SuperCall;
import net.bytebuddy.implementation.bind.annotation.This;

import net.fabricmc.loader.impl.discovery.ModCandidateImpl;
import net.fabricmc.loader.impl.game.GameProvider.BuiltinMod;
import net.fabricmc.loader.impl.metadata.DependencyOverrides;
import net.fabricmc.loader.impl.metadata.LoaderModMetadata;
import net.fabricmc.loader.impl.metadata.VersionOverrides;
import net.fabricmc.loader.impl.util.log.Log;
import net.fabricmc.loader.impl.util.log.LogCategory;

import java.util.concurrent.Callable;

public class ChaoticLoadInit{

    public static final String version = "0.5.0";
    public static final String id = "chaoticload";
    public static final String name = "ChaoticLoad";

    public static String game_version;
    
    public static final Class<ModCandidateImpl> mci_class = ModCandidateImpl.class;

    static Method mci_create_builtin;
    static Method mci_create_plain;
    static Method mci_create_nested;

    public static void setup_ref() {
        try {
            mci_create_builtin = mci_class.getDeclaredMethod("createBuiltin", BuiltinMod.class, VersionOverrides.class, DependencyOverrides.class);
            mci_create_plain = mci_class.getDeclaredMethod("createPlain", List.class, LoaderModMetadata.class, boolean.class, Collection.class);
            mci_create_nested = mci_class.getDeclaredMethod("createNested", String.class, long.class, LoaderModMetadata.class, boolean.class, Collection.class);

            mci_create_builtin.setAccessible(true);
            mci_create_plain.setAccessible(true);
            mci_create_nested.setAccessible(true);
        }
        catch (NoSuchMethodException e) { throw new RuntimeException("ModCandidateImpl methods not found", e); }
        catch (SecurityException e) { throw new RuntimeException("setAccessible was blocked", e); }
    }

    // "I really don't know what I should do... I screwed it up again. If you don't need to look up by fab, I can continue loading 'em pleaseeee—"

    public static final VersionOverrides version_or = new VersionOverrides();
    public static DependencyOverrides dep_or;

    private static boolean can_continue;
    private static GameProvider provider;

    private static Path config_file;

    public static class ChaoticLoadConfig {

        private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

        public static boolean use_fab_solver = false;
        public static int finder_timeout = 600;
        public static int parser_timeout = 600;
        public static List<Path> expanded_modpath = new ArrayList<>();

        private static class Dto {
            boolean use_fab_solver = false;
            int finder_timeout = 600;
            int parser_timeout = 600;
            List<String> expanded_modpath = new ArrayList<>();
        }

        public static void load() {
            if (config_file == null) {
                String msg = "The config file is null";
                SetErrorMessage.set_info(msg);
                Log.error(LogCategory.GENERAL, msg);
                return;
            }

            if (Files.notExists(config_file)) {
                defaults();
                create();
                return;
            }

            try {
                String json = Files.readString(config_file, StandardCharsets.UTF_8);
                Dto dto = GSON.fromJson(json, Dto.class);

                if (dto == null) {
                    defaults();
                    return;
                }
                apply(dto);

            } catch (IOException | RuntimeException e) {
                String msg = MessageFormat.format("An error occurred: {0} during reading file: {1}", e.getClass().getSimpleName(), config_file);
                SetErrorMessage.set_info(msg);
                Log.error(LogCategory.GENERAL, msg, e);
                defaults();
            }
        }

        private static void apply(Dto dto) {
            use_fab_solver = dto.use_fab_solver;
            finder_timeout = dto.finder_timeout;
            parser_timeout = dto.parser_timeout;

            List<Path> paths = new ArrayList<>();
            if (dto.expanded_modpath != null) {
                for (String s : dto.expanded_modpath) {
                    if (s != null && !s.isBlank()) {
                        try { paths.add(Paths.get(s)); }
                        catch (InvalidPathException ignored) { }
                    }
                }
            }
            expanded_modpath = paths;
        }

        private static Dto to_dto() {
            Dto dto = new Dto();
            dto.use_fab_solver = use_fab_solver;
            dto.finder_timeout = finder_timeout;
            dto.parser_timeout = parser_timeout;

            List<String> list = new ArrayList<>();
            if (expanded_modpath != null) { for (Path p : expanded_modpath) { if (p != null) list.add(p.toString()); } }
            dto.expanded_modpath = list;
            return dto;
        }

        private static void create() {
            try {
                Path parent = config_file.getParent();
                if (parent != null) { Files.createDirectories(parent); }
                Files.writeString(config_file, GSON.toJson(to_dto()), StandardCharsets.UTF_8);
            }
            catch (IOException e) {
                String msg = MessageFormat.format("An error occurred: {0} during writing file: {1}", e.getClass().getSimpleName(), config_file);
                SetErrorMessage.set_info(msg);
                Log.error(LogCategory.GENERAL, msg, e);
            }
        }

        private static void defaults() {
            use_fab_solver = false;
            finder_timeout = 600;
            parser_timeout = 600;
            expanded_modpath = new ArrayList<>();
        }
    }

    public static void load_config(@This net.fabricmc.loader.impl.FabricLoaderImpl target, @Argument(0) GameProvider provider, @SuperCall Callable<?> callable) throws Exception {
        callable.call();
        can_continue = provider != null;
        if (can_continue){
            ChaoticLoadInit.dep_or = new DependencyOverrides(target.getConfigDir());
            ChaoticLoadInit.provider = provider;
            game_version = provider.getRawGameVersion();
            config_file = target.getConfigDir().resolve("chaoticload.json");
            ChaoticLoadConfig.load();
        }
    }

    // For some reasons, it can't depend LogCategory.createCustom().
    public static void init(@This net.fabricmc.loader.impl.FabricLoaderImpl target, @SuperCall Callable<?> callable) throws Exception {
        if (can_continue){
            EntryPoint.paths.add(0, target.getGameDir().resolve("mods"));
            EntryPoint.paths.add(0, target.getGameDir().resolve("mods/chaoticload"));
        }
        else { }
        callable.call(); // Fab will check provider again, then throw an error
        setup_ref();
    }
}