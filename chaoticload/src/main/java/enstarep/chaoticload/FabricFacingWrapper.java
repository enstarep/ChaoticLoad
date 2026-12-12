package enstarep.chaoticload;

class FabricFacingWrapper{

    @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class) public static boolean get_mod_candidate(@Advice.Argument(0) String mod_id, @Advice.Return(readOnly = false) ModCandidateImpl candidate) {
        ChaoticLoadSetup.ModContainer m = ChaoticLoadSetup.mods_map.get(mod_id);
        if (m != null){
            if (m.type.equals("builtin")){ candidate = ChaoticLoadInit.mci_create_builtin(new net.fabricmc.loader.impl.game.GameProvider.BuiltinMod(null, m.metadata), ChaoticLoadInit.version_or, ChaoticLoadInit.dep_or); }
            else if (m.type.equals("plain")) { candidate = ChaoticLoadInit.mci_create_plain(); }
            else if (m.type.equals("nested")) { candidate = ChaoticLoadInit.mci_create_nested(); }
            else {
                String error_msg = "Mod ID: " + m.mod_id + ": Unknown mod type: " + m.type;
                SetErrorMessage.set_info(error_msg);
                throw new RuntimeException(error_msg);
            }
        }
        else { candidate = null; }

		return true;
	}

    @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class) public static boolean get_mod_container(@Advice.Return(readOnly = false) boolean loaded) {
        
		return true;
	}

    @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class) public static boolean get_all_mods(@Advice.Return(readOnly = false) boolean loaded) {

		return true;
	}

    @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class) public static boolean get_mods_internal(@Advice.Return(readOnly = false) boolean loaded) {

		return true;
	}

    @Advice.OnMethodEnter(skipOn = Advice.OnNonDefaultValue.class) public static boolean is_mod_loaded(@Advice.Argument(0) String mod_id, @Advice.Return(readOnly = false) boolean loaded){
        loaded = ChaoticLoadSetup.mods_map.containsKey(mod_id);
        return true;
    }
}