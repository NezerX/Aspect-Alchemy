package nezerx.aspectalchemy.init;

import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.block.entity.AspectCauldronBlockEntity;
import nezerx.aspectalchemy.block.entity.PlacedBottlesBlockEntity;
import nezerx.aspectalchemy.block.entity.SpilledPotionBlockEntity;

import java.util.Set;

public class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(AspectAlchemyMod.MOD_ID, Registries.BLOCK_ENTITY_TYPE);

    public static final RegistrySupplier<BlockEntityType<AspectCauldronBlockEntity>> ASPECT_CAULDRON = BLOCK_ENTITIES.register("aspect_cauldron",
            () -> new BlockEntityType<>(AspectCauldronBlockEntity::new, Set.of(ModBlocks.ASPECT_CAULDRON.get()))
    );

    public static final RegistrySupplier<BlockEntityType<SpilledPotionBlockEntity>> SPILLED_POTION = BLOCK_ENTITIES.register("spilled_potion",
            () -> new BlockEntityType<>(SpilledPotionBlockEntity::new, Set.of(ModBlocks.SPILLED_POTION.get()))
    );

    public static final RegistrySupplier<BlockEntityType<PlacedBottlesBlockEntity>> PLACED_BOTTLES = BLOCK_ENTITIES.register("placed_bottles",
            () -> new BlockEntityType<>(PlacedBottlesBlockEntity::new, Set.of(ModBlocks.PLACED_BOTTLES.get()))
    );

    public static void register() {
        BLOCK_ENTITIES.register();
    }
}
