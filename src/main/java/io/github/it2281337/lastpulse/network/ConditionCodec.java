package io.github.it2281337.lastpulse.network;

import io.github.it2281337.lastpulse.pharmacology.Condition;
import io.github.it2281337.lastpulse.pharmacology.Exposure;
import io.github.it2281337.lastpulse.pharmacology.Substance;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import java.util.EnumMap;
import net.minecraft.network.codec.StreamCodec;

import static io.github.it2281337.lastpulse.pharmacology.Substance.*;

enum ConditionCodec implements StreamCodec<ByteBuf, Condition> {
    INSTANCE;

    // Protocol 5 fixes the order independently of enum ordinals.
    private static final Substance[] ORDER = {VELIN, SEPTARA, VENEX, COAGEL, IMPULS, SOMNIL, REVITA};

    @Override
    public void encode(ByteBuf buf, Condition value) {
        buf.writeByte(value.grime()).writeByte(value.systemic()).writeByte(value.temperature());
        for (var substance : ORDER) {
            var e = value.get(substance);
            buf.writeByte(e.level()).writeByte(e.tolerance()).writeByte(e.withdrawal());
        }
    }

    @Override
    public Condition decode(ByteBuf buf) {
        int grime = meter(buf), systemic = meter(buf), temperature = meter(buf);
        var drugs = new EnumMap<Substance, Exposure>(Substance.class);
        for (var substance : ORDER) {
            drugs.put(substance, new Exposure(meter(buf), meter(buf), meter(buf)));
        }
        return new Condition(grime, systemic, temperature, drugs);
    }

    private static int meter(ByteBuf buf) {
        int value = buf.readUnsignedByte();
        if (value > 100) throw new DecoderException("Invalid condition value");
        return value;
    }
}
