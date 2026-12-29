package net.boulangermod.boulanger.recipe;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * A single step in a dough process pipeline.
 * Minutes-native (converted to ticks via durationTicks()).
 */
public record ProcessingStep(
        StepType type,
        int minutes,
        int temperatureC
) {
    public static final int MAX_MINUTES = 60 * 24 * 7;

    /** A zero temperature means this operation has no temperature requirement. */
    public ProcessingStep(StepType type, int minutes) {
        this(type, minutes, 0);
    }

    public ProcessingStep {
        if (type == null) throw new NullPointerException("type");
        if (minutes < 0 || minutes > MAX_MINUTES || temperatureC < 0 || temperatureC > 500) {
            throw new IllegalArgumentException("Invalid duration or temperature");
        }
    }

    public static final Codec<ProcessingStep> CODEC = RecordCodecBuilder.create(i -> i.group(
            StepType.CODEC.fieldOf("type").forGetter(ProcessingStep::type),
            Codec.intRange(0, MAX_MINUTES).fieldOf("minutes").forGetter(ProcessingStep::minutes),
            Codec.intRange(0, 500).optionalFieldOf("temperature_c", 0).forGetter(ProcessingStep::temperatureC)
    ).apply(i, ProcessingStep::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, ProcessingStep> STREAM_CODEC =
            StreamCodec.of(
                    (buf, v) -> {
                        StepType.STREAM_CODEC.encode(buf, v.type());
                        buf.writeVarInt(v.minutes());
                        buf.writeVarInt(v.temperatureC());
                    },
                    buf -> new ProcessingStep(
                            StepType.STREAM_CODEC.decode(buf),
                            buf.readVarInt(),
                            buf.readVarInt()
                    )
            );

    /**
     * @return duration in game ticks (20 ticks/sec)
     */
    public int durationTicks() {
        // 20 ticks/sec * 60 sec/min
        return minutes * 20 * 60;
    }
}
