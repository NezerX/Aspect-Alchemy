package nezerx.aspectalchemy.init;

import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import nezerx.aspectalchemy.AspectAlchemyMod;
import nezerx.aspectalchemy.block.AspectCauldronBlock;
import nezerx.aspectalchemy.block.AspectEmptyCauldronBlock;
import nezerx.aspectalchemy.block.PlacedBottlesBlock;
import nezerx.aspectalchemy.block.SpilledPotionBlock;

import java.util.function.Function;

public class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(AspectAlchemyMod.MOD_ID, Registries.BLOCK);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(AspectAlchemyMod.MOD_ID, Registries.ITEM);

    public static final RegistrySupplier<Block> ASPECT_EMPTY_CAULDRON = registerBlock("aspect_empty_cauldron",
            props -> new AspectEmptyCauldronBlock(props
                    .noOcclusion()
                    .randomTicks()
                    .strength(2.0f, 3.0f)
                    .requiresCorrectToolForDrops())
    );

    public static final RegistrySupplier<Block> ASPECT_CAULDRON = registerBlock("aspect_cauldron",
            props -> new AspectCauldronBlock(props
                    .noOcclusion()
                    .strength(2.0f, 3.0f)
                    .requiresCorrectToolForDrops())
    );

    public static final RegistrySupplier<Block> SPILLED_POTION = BLOCKS.register("spilled_potion",
            () -> new SpilledPotionBlock(BlockBehaviour.Properties.of()
                    .setId(ResourceKey.create(
                            Registries.BLOCK,
                            Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "spilled_potion")
                    ))
                    .noCollision()
                    .replaceable()
                    .noOcclusion()
                    .strength(0.0F)
                    .noLootTable()
                    .pushReaction(PushReaction.POPPED))
    );

    public static final RegistrySupplier<Block> PLACED_BOTTLES = BLOCKS.register("placed_bottles",
            () -> new PlacedBottlesBlock(BlockBehaviour.Properties.of()
                    .setId(ResourceKey.create(
                            Registries.BLOCK,
                            Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, "placed_bottles")
                    ))
                    .noOcclusion()
                    .instabreak()
                    .lightLevel(PlacedBottlesBlock::lightLevelFor)
                    .noLootTable()
                    .pushReaction(PushReaction.POPPED))
    );

    private static RegistrySupplier<Block> registerBlock(String name, Function<BlockBehaviour.Properties, Block> factory) {
        Identifier id = Identifier.fromNamespaceAndPath(AspectAlchemyMod.MOD_ID, name);
        ResourceKey<Block> blockKey = ResourceKey.create(Registries.BLOCK, id);
        ResourceKey<Item> itemKey = ResourceKey.create(Registries.ITEM, id);
        RegistrySupplier<Block> block = BLOCKS.register(name, () ->
                factory.apply(BlockBehaviour.Properties.ofFullCopy(Blocks.CAULDRON).setId(blockKey)));
        ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties().setId(itemKey)));
        return block;
    }

    public static void register() {
        BLOCKS.register();
        ITEMS.register();
    }
}
