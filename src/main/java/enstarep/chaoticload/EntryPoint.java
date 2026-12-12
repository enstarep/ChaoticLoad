package enstarep.chaoticload;

import net.bytebuddy.agent.builder.AgentBuilder;
import net.bytebuddy.asm.Advice;
import net.bytebuddy.description.method.MethodGraph;
import net.bytebuddy.implementation.MethodDelegation;
import net.bytebuddy.matcher.ElementMatchers;

import net.fabricmc.loader.impl.util.log.Log;
import net.fabricmc.loader.impl.util.log.LogCategory;

import java.lang.instrument.Instrumentation;
import java.text.MessageFormat;

public class EntryPoint{

    public static final List<Path> paths = new ArrayList<>();

    public static void premain(String agent_args, Instrumentation inst) {

        // -javaagent:/path/chaoticload.jar=path=/path/mods;/path/test_mods,launcher=
        if (agent_args != null){
            if (agent_args.startsWith("path=") && agent_args.length() > 5){
                for (String part : agent_args.substring(5).split(";")) {
                    part = part.trim();
                    if (!part.isEmpty()) { paths.add(Paths.get(part)); }
                }
            else { Log.warn(LogCategory.GENERAL, MessageFormat.format("[ChaoticLoad] Unknown agent argument: {0}", agent_args)); }
            }
        }

        new AgentBuilder.Default()
            .type(ElementMatchers.named("net.fabricmc.loader.impl.FabricLoaderImpl"))
            .transform((builder, type, class_loader, module, protection_domain) ->
            builder.method(ElementMatchers.named("setGameProvider")
                                            .and(ElementMatchers.takesArguments(1))
                                            .and(ElementMatchers.returns(void.class)))
                                            .intercept(MethodDelegation.to(ChaoticLoadInit.class).filter(ElementMatchers.named("load_config"))))
            .installOn(inst);

        new AgentBuilder.Default()
            .type(ElementMatchers.named("net.fabricmc.loader.impl.FabricLoaderImpl"))
            .transform((builder, type, class_loader, module, protection_domain) ->
            builder.method(ElementMatchers.named("load")
                                            .and(ElementMatchers.takesArguments(0))
                                            .and(ElementMatchers.returns(void.class)))
                                            .intercept(MethodDelegation.to(ChaoticLoadInit.class).filter(ElementMatchers.named("init"))))
            .installOn(inst);
    
        new AgentBuilder.Default()
            .type(ElementMatchers.named("net.fabricmc.loader.impl.gui.FabricGuiEntry"))
            .transform((builder, type, class_loader, module, protection_domain) ->
            builder.method(ElementMatchers.named("displayError")
                                            .and(ElementMatchers.takesArguments(4))
                                            .and(ElementMatchers.returns(void.class)))
                                            .intercept(MethodDelegation.to(SetErrorMessage.class).filter(ElementMatchers.named("display_error"))))
            .installOn(inst);

        new AgentBuilder.Default()
            .type(ElementMatchers.named("net.fabricmc.loader.impl.FabricLoaderImpl"))
            .transform((builder, type, class_loader, module, protection_domain) ->
            builder.method(ElementMatchers.named("setup")
                                            .and(ElementMatchers.isPrivate())
                                            .and(ElementMatchers.takesArguments(0))
                                            .and(ElementMatchers.returns(void.class)))
                                            .intercept(Advice.to(ChaoticLoadSetup.class).filter(ElementMatchers.named("enter"))))
            .installOn(inst);


        new AgentBuilder.Default()
            .type(ElementMatchers.named("net.fabricmc.loader.impl.FabricLoaderImpl"))
            .transform((builder, type, class_loader, module, protection_domain) ->
            builder.method(ElementMatchers.named("finishModLoading")
                                            .and(ElementMatchers.isPrivate())
                                            .and(ElementMatchers.takesArguments(0))
                                            .and(ElementMatchers.returns(void.class)))
                                            .intercept(Advice.to(ChaoticLoadSetup.class).filter(ElementMatchers.named("empty_method"))))
            .installOn(inst);

        new AgentBuilder.Default()
            .type(ElementMatchers.named("net.fabricmc.loader.impl.FabricLoaderImpl"))
            .transform((builder, type, class_loader, module, protection_domain) ->
            builder.method(ElementMatchers.named("getModCandidate")
                                            .and(ElementMatchers.takesArguments(1))
                                            .and(ElementMatchers.returns(ModCandidateImpl.class)))
                                            .intercept(Advice.to(FabricFacingWrapper.class).filter(ElementMatchers.named("get_mod_candidate"))))
            .installOn(inst);

        new AgentBuilder.Default()
            .type(ElementMatchers.named("net.fabricmc.loader.impl.FabricLoaderImpl"))
            .transform((builder, type, class_loader, module, protection_domain) ->
            builder.method(ElementMatchers.named("getModContainer")
                                            .and(ElementMatchers.takesArguments(1))
                                            .and(ElementMatchers.returns(Optional.class))) // We declare Optional.class because of type erasure 
                                            .intercept(Advice.to(FabricFacingWrapper.class).filter(ElementMatchers.named("get_mod_container"))))
            .installOn(inst);

        new AgentBuilder.Default()
            .type(ElementMatchers.named("net.fabricmc.loader.impl.FabricLoaderImpl"))
            .transform((builder, type, class_loader, module, protection_domain) ->
            builder.method(ElementMatchers.named("getAllMods")
                                            .and(ElementMatchers.takesArguments(0))
                                            .and(ElementMatchers.returns(void.class)))
                                            .intercept(Advice.to(FabricFacingWrapper.class).filter(ElementMatchers.named("get_all_mods"))))
            .installOn(inst);

        new AgentBuilder.Default()
            .type(ElementMatchers.named("net.fabricmc.loader.impl.FabricLoaderImpl"))
            .transform((builder, type, class_loader, module, protection_domain) ->
            builder.method(ElementMatchers.named("getModsInternal")
                                            .and(ElementMatchers.takesArguments(0))
                                            .and(ElementMatchers.returns(List.class)))
                                            .intercept(Advice.to(FabricFacingWrapper.class).filter(ElementMatchers.named("get_mods_internal"))))
            .installOn(inst);

        new AgentBuilder.Default()
            .type(ElementMatchers.named("net.fabricmc.loader.impl.FabricLoaderImpl"))
            .transform((builder, type, class_loader, module, protection_domain) ->
            builder.method(ElementMatchers.named("isModLoaded")
                                            .and(ElementMatchers.takesArguments(1))
                                            .and(ElementMatchers.returns(boolean.class)))
                                            .intercept(Advice.to(FabricFacingWrapper.class).filter(ElementMatchers.named("is_mod_loaded"))))
            .installOn(inst);

    }
}