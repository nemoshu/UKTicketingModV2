package uk.co.nemoshu.uk_ticketing_mod.minecraft.adapter;

import uk.co.nemoshu.uk_ticketing_mod.core.common.CardNumber;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public final class CardIdentityCodecs {
    public static final Codec<CardNumber> PERSISTENT = Codec.STRING.comapFlatMap(value ->
            value.isBlank() ? DataResult.error(() -> "card number must not be blank")
                    : DataResult.success(new CardNumber(value)), CardNumber::value);
    public static final StreamCodec<ByteBuf, CardNumber> NETWORK = ByteBufCodecs.fromCodec(PERSISTENT);

    private CardIdentityCodecs() {
    }
}
