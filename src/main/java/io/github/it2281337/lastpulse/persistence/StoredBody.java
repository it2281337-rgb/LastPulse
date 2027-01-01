package io.github.it2281337.lastpulse.persistence;

import com.mojang.logging.LogUtils;
import io.github.it2281337.lastpulse.anatomy.BodyState;
import io.github.it2281337.lastpulse.physiology.Vitals;
import io.github.it2281337.lastpulse.physiology.PatientState;
import io.github.it2281337.lastpulse.pharmacology.Condition;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.attachment.IAttachmentSerializer;

record StoredBody(PatientState patient, Tag unrecognized) {
    StoredBody(BodyState state, Vitals vitals, Condition condition, Tag unrecognized) {
        this(new PatientState(state, vitals, condition), unrecognized);
    }

    BodyState state() { return patient.body(); }
    Vitals vitals() { return patient.vitals(); }
    Condition condition() { return patient.condition(); }

    static StoredBody fresh() {
        return new StoredBody(PatientState.healthy(), null);
    }

    StoredBody afterClone(boolean death) {
        return death && unrecognized == null ? fresh() : this;
    }

    static final class Serializer implements IAttachmentSerializer<Tag, StoredBody> {
        @Override
        public StoredBody read(IAttachmentHolder holder, Tag tag, HolderLookup.Provider provider) {
            try {
                if (!(tag instanceof CompoundTag data)) throw new IllegalArgumentException("Expected compound");
                return BodyCodec.decodeStored(data);
            } catch (IllegalArgumentException ex) {
                LogUtils.getLogger().warn("Last Pulse: preserving unreadable body read-only ({})", ex.getMessage());
                return new StoredBody(PatientState.healthy(), tag.copy());
            }
        }

        @Override
        public Tag write(StoredBody body, HolderLookup.Provider provider) {
            return body.unrecognized == null ? BodyCodec.encodeStored(body) : body.unrecognized.copy();
        }
    }
}
