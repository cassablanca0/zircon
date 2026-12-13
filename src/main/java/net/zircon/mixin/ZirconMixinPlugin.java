package net.zircon.mixin;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Safely disables individual Zircon Mixins if a mod known to modify the same
 * target method is present.
 */
public final class ZirconMixinPlugin implements IMixinConfigPlugin {
	private static final Logger LOGGER = LoggerFactory.getLogger("zircon");

	private static final Map<String, List<String>> KNOWN_CONFLICTS = Map.of(
		"net.zircon.mixin.PacketByteBufNbtMixin", List.of(),
		"net.zircon.mixin.PacketByteBufCodecMixin", List.of()
	);

	@Override
	public void onLoad(String mixinPackage) {
	}

	@Override
	public String getRefMapperConfig() {
		return null;
	}

	@Override
	public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
		List<String> conflictingMods = KNOWN_CONFLICTS.get(mixinClassName);
		if (conflictingMods != null) {
			FabricLoader loader = FabricLoader.getInstance();
			for (String modId : conflictingMods) {
				if (loader.isModLoaded(modId)) {
					LOGGER.info("Disabling {} due to detected compatibility conflict with mod '{}'", mixinClassName, modId);
					return false;
				}
			}
		}
		return true;
	}

	@Override
	public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
	}

	@Override
	public List<String> getMixins() {
		return null;
	}

	@Override
	public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
	}

	@Override
	public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
	}
}
