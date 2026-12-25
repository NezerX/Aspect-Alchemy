package nezerx.aspectalchemy.init;

import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.block.entity.AspectCauldronBlockEntity;
import nezerx.aspectalchemy.block.entity.PlacedBottlesBlockEntity;
import nezerx.aspectalchemy.block.entity.SpilledPotionBlockEntity;

public class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(AspectAlchemyMod.MOD_ID, Registries.BLOCK_ENTITY_TYPE);

    public static final RegistrySupplier<BlockEntityType<AspectCauldronBlockEntity>> ASPECT_CAULDRON = BLOCK_ENTITIES.register("aspect_cauldron",
            () -> BlockEntityType.Builder.of(AspectCauldronBlockEntity::new,
                    ModBlocks.ASPECT_CAULDRON.get()).build(null)   // <-- это ок, лямбда уже есть
    );

    public static final RegistrySupplier<BlockEntityType<SpilledPotionBlockEntity>> SPILLED_POTION = BLOCK_ENTITIES.register("spilled_potion",
            () -> BlockEntityType.Builder.of(SpilledPotionBlockEntity::new,
                    ModBlocks.SPILLED_POTION.get()).build(null)
    );

    public static final RegistrySupplier<BlockEntityType<PlacedBottlesBlockEntity>> PLACED_BOTTLES = BLOCK_ENTITIES.register("placed_bottles",
            () -> BlockEntityType.Builder.of(PlacedBottlesBlockEntity::new,
                    ModBlocks.PLACED_BOTTLES.get()).build(null)
    );

    public static void register() {
        BLOCK_ENTITIES.register();
    }
}