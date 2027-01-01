package io.github.it2281337.lastpulse.network;

import io.github.it2281337.lastpulse.anatomy.OrganState;
import io.github.it2281337.lastpulse.physiology.Vitals;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import net.minecraft.network.codec.StreamCodec;

/** Fixed 17-byte owner view. Bleeding rates retain hundredths per second. */
final class VitalsCodec implements StreamCodec<ByteBuf, Vitals> {
    static final VitalsCodec INSTANCE = new VitalsCodec();

    private VitalsCodec() {}

    static Vitals rounded(Vitals v) {
        return new Vitals(Math.round(v.blood()), Math.round(v.external() * 100) / 100.0,
                Math.round(v.internal() * 100) / 100.0, Math.round(v.pressure()), Math.round(v.pulse()),
                Math.round(v.oxygen()), new OrganState(Math.round(v.brain())), Math.round(v.consciousness()),
                Math.round(v.pain()), Math.round(v.adrenaline()), Math.round(v.clotting()), v.phaseTicks(), v.phase(),
                Math.round(v.respiration()), v.rhythm());
    }

    @Override
    public void encode(ByteBuf out, Vitals value) {
        Vitals v = rounded(value);
        out.writeByte((int) v.blood());
        out.writeShort((int) Math.round(v.external() * 100));
        out.writeShort((int) Math.round(v.internal() * 100));
        out.writeByte((int) v.pressure());
        out.writeByte((int) v.pulse());
        out.writeByte((int) v.oxygen());
        out.writeByte((int) v.brain());
        out.writeByte((int) v.consciousness());
        out.writeByte((int) v.pain());
        out.writeByte((int) v.adrenaline());
        out.writeByte((int) v.clotting());
        out.writeByte(v.phaseTicks());
        out.writeByte(switch (v.phase()) {
            case STABLE -> 0;
            case SHOCK -> 1;
            case FAINT -> 2;
            case CRITICAL -> 3;
        });
        out.writeByte((int) v.respiration());
        out.writeByte(switch (v.rhythm()) {
            case REGULAR -> 0;
            case IRREGULAR -> 1;
            case ARREST -> 2;
        });
    }

    @Override
    public Vitals decode(ByteBuf in) {
        return new Vitals(in.readUnsignedByte(), in.readUnsignedShort() / 100.0, in.readUnsignedShort() / 100.0,
                in.readUnsignedByte(), in.readUnsignedByte(), in.readUnsignedByte(), new OrganState(in.readUnsignedByte()),
                in.readUnsignedByte(), in.readUnsignedByte(), in.readUnsignedByte(), in.readUnsignedByte(),
                in.readUnsignedByte(), switch (in.readUnsignedByte()) {
                    case 0 -> Vitals.Phase.STABLE;
                    case 1 -> Vitals.Phase.SHOCK;
                    case 2 -> Vitals.Phase.FAINT;
                    case 3 -> Vitals.Phase.CRITICAL;
                    default -> throw new DecoderException("Unknown Last Pulse phase");
                }, in.readUnsignedByte(), switch (in.readUnsignedByte()) {
                    case 0 -> Vitals.Rhythm.REGULAR;
                    case 1 -> Vitals.Rhythm.IRREGULAR;
                    case 2 -> Vitals.Rhythm.ARREST;
                    default -> throw new DecoderException("Unknown Last Pulse rhythm");
                });
    }
}
