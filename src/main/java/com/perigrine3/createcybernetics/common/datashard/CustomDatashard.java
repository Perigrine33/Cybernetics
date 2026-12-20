package com.perigrine3.createcybernetics.common.datashard;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.perigrine3.createcybernetics.CreateCybernetics;
import com.perigrine3.createcybernetics.item.ModItems;
import com.perigrine3.createcybernetics.item.generic.InfologTextData;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;

import java.util.Locale;

@EventBusSubscriber(modid = CreateCybernetics.MODID, bus = EventBusSubscriber.Bus.MOD)
public record CustomDatashard(String title, String text, int color) {
    public static final ResourceKey<Registry<CustomDatashard>> KEY = ResourceKey.createRegistryKey(
            ResourceLocation.fromNamespaceAndPath(CreateCybernetics.MODID, "datashard"));

    private static final int LORE_BLACK = 0x303030;
    private static final Codec<Integer> RGB_CODEC = Codec.STRING.comapFlatMap(
            value -> value.matches("#[0-9a-fA-F]{6}")
                    ? DataResult.success(Integer.parseInt(value.substring(1), 16))
                    : DataResult.error(() -> "Expected a color in #RRGGBB format"),
            color -> String.format(Locale.ROOT, "#%06X", color)
    );

    public static final Codec<CustomDatashard> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.string(1, 32).validate(title -> title.isBlank()
                    ? DataResult.error(() -> "Datashard title cannot be blank")
                    : DataResult.success(title)).fieldOf("title").forGetter(CustomDatashard::title),
            // This bound also keeps the text within NBT's modified UTF-8 string limit.
            Codec.string(0, 20_000).fieldOf("text").forGetter(CustomDatashard::text),
            RGB_CODEC.optionalFieldOf("color", LORE_BLACK).forGetter(CustomDatashard::color)
    ).apply(instance, CustomDatashard::new));

    @SubscribeEvent
    public static void register(DataPackRegistryEvent.NewRegistry event) {
        event.dataPackRegistry(KEY, CODEC);
    }

    public ItemStack createStack() {
        ItemStack stack = new ItemStack(ModItems.DATA_SHARD_INFOLOG.get());
        InfologTextData.setTitle(stack, title);
        InfologTextData.setText(stack, text);
        InfologTextData.setLocked(stack, true);
        stack.set(DataComponents.DYED_COLOR, new DyedItemColor(color, false));
        return stack;
    }
}
