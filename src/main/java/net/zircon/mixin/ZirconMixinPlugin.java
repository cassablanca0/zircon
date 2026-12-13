package net.zircon.mixin;

import net.fabricmc.loader.api.FabricLoader;
import org.objectweb.asm.tree.ClassNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Safely disables individual overlapping Zircon Mixins when known networking
 * or optimization mods are present, while keeping non-overlapping mixins active.
 */
public final class ZirconMixinPlugin implements IMixinConfigPlugin {
	private static final Logger LOGGER = LoggerFactory.getLogger("zircon");

	private static final List<String> MONITORED_MODS = List.of(
		"krypton",
		"raknetify",
		"viafabricplus",
		"packetfixer",
		"c2me"
	);

	// Only mixins that directly overlap with a mod's target methods should be listed here.
	// PacketByteBufNbtMixin and PacketByteBufCodecMixin do not overlap with Krypton or the
	// other monitored mods, so they remain active alongside them.
	private static final Map<String, List<String>> OVERLAPPING_MODS = Map.of(
		"net.zircon.mixin.PacketByteBufNbtMixin", List.of(),
		"net.zircon.mixin.PacketByteBufCodecMixin", List.of()
	);

	private final List<String> loadedMonitoredMods = new ArrayList<>();

	@Override
	public void onLoad(String mixinPackage) {
		FabricLoader loader = FabricLoader.getInstance();
		for (String modId : MONITORED_MODS) {
			if (loader.isModLoaded(modId)) {
				loadedMonitoredMods.add(modId);
			}
		}

		if (!loadedMonitoredMods.isEmpty()) {
			List<String> disabled = new ArrayList<>();
			for (Map.Entry<String, List<String>> entry : OVERLAPPING_MODS.entrySet()) {
				for (String modId : entry.getValue()) {
					if (loadedMonitoredMods.contains(modId)) {
						disabled.add(entry.getKey());
						break;
					}
				}
			}
			if (disabled.isEmpty()) {
				LOGGER.info("Detected compatible networking/optimization mods {}; all Zircon mixins remain active", loadedMonitoredMods);
			} else {
				LOGGER.info("Detected mods {}; disabling overlapping Zircon mixins: {}", loadedMonitoredMods, disabled);
			}
		}
	}

	@Override
	public String getRefMapperConfig() {
		return null;
	}

	@Override
	public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
		List<String> conflictingMods = OVERLAPPING_MODS.get(mixinClassName);
		if (conflictingMods != null) {
			for (String modId : conflictingMods) {
				if (loadedMonitoredMods.contains(modId)) {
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
