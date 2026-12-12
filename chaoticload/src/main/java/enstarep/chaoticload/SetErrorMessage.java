package enstarep.chaoticload;

import net.bytebuddy.implementation.bind.annotation.FieldValue;
import net.bytebuddy.implementation.bind.annotation.Origin;
import net.bytebuddy.implementation.bind.annotation.SuperCall;
import net.bytebuddy.implementation.bind.annotation.This;

import java.lang.reflect.Method;
import java.util.concurrent.Callable;

import net.fabricmc.loader.impl.gui.FabricStatusTree;
import net.fabricmc.loader.impl.util.SystemProperties;
import net.fabricmc.loader.impl.util.Localization;
import net.fabricmc.loader.impl.metadata.DependencyOverrides;
import net.fabricmc.loader.impl.FabricLoaderImpl;
import net.fabricmc.loader.impl.util.log.Log;
import net.fabricmc.loader.impl.util.log.LogCategory;

public class SetErrorMessage{

    private static volatile String info = "[ChaoticLoad] Nothing to report";

    private static boolean has_info = false;

    public static void set_info(String msg){
        if (msg != null){
            if (!has_info){ info = "[ChaoticLoad] " + msg; }
            else { info = info + "\n" + msg; }
        }
    }
    public static String get_info(){ return info; }

    public static void display_error(@Argument(0) String main_text,
                                    @Argument(1) Throwable exception,
                                    @Argument(2) Consumer<FabricStatusTree> tree_customiser,
                                    @Argument(3) boolean exit_after
                                    ) throws Exception {

        boolean isCI = System.getenv("CI") != null;
        boolean isNoGui = SystemProperties.isSet(SystemProperties.NO_GUI);

        GameProvider provider = FabricLoaderImpl.INSTANCE.tryGetGameProvider();

        if (!isCI && !isNoGui && !GraphicsEnvironment.isHeadless() && (provider == null || provider.canOpenErrorGui())){
            String title = "Fabric " + net.fabricmc.loader.impl.FabricLoaderImpl.VERSION;
            FabricStatusTree tree = new FabricStatusTree(title, main_text);
			FabricStatusTab crash_tab = tree.addTab(Localization.format("gui.tab.crash"));

			if (exception != null) { crash_tab.node.addCleanedException(exception); } 
            else { crash_tab.node.addMessage(Localization.format("gui.error.missingException"), FabricStatusTree.FabricTreeWarningLevel.NONE); }

            crash_tab.node.addMessage(info, FabricStatusTree.FabricTreeWarningLevel.WARN); // We set it to warn, because it can automatically expand

            DependencyOverrides dependency_overrides = FabricLoaderImpl.INSTANCE.getDependencyOverrides();

			if (dependency_overrides != null && !dependency_overrides.getAffectedModIds().isEmpty()) { crash_tab.node.addMessage(Localization.format("gui.error.dependencyOverrides", String.join(", ", dependency_overrides.getAffectedModIds())), FabricStatusTree.FabricTreeWarningLevel.WARN); }

            tree.addButton(Localization.format("gui.button.exit"), FabricStatusTree.FabricBasicButtonType.CLICK_ONCE).makeClose();
			tree_customiser.accept(tree);
            
            try{ net.fabricmc.loader.impl.gui.FabricGuiEntry.open(tree); }
            catch (Exception e){
                if (exit_after) { Log.warn(LogCategory.GENERAL, "Failed to open the error gui!", e); }
                else { throw new RuntimeException("Failed to open the error gui!", e); }
            }

        }

        Log.info(LogCategory.GENERAL, info);

        if (exit_after) { System.exit(1); }

    }
}