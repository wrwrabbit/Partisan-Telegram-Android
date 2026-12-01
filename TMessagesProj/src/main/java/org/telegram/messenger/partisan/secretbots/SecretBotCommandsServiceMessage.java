package org.telegram.messenger.partisan.secretbots;

import org.telegram.messenger.partisan.PartisanLog;
import org.telegram.tgnet.NativeByteBuffer;
import org.telegram.tgnet.TLRPC;
import org.telegram.tgnet.Vector;

import java.util.ArrayList;

public class SecretBotCommandsServiceMessage {
    public static final int constructor = 0x7d8a4b21;

    private static final int RANDOM_PREFIX_LENGTH = 16;
    private static final byte[] MAGIC = new byte[]{'E', '2', 'E', 'B', 'O', 'T', 'C', 'M'};
    private static final byte VERSION = 0x01;
    private static final int HEADER_LENGTH = RANDOM_PREFIX_LENGTH + MAGIC.length + 1;

    public long random_id;
    public ArrayList<TLRPC.BotCommand> commands = new ArrayList<>();

    public static SecretBotCommandsServiceMessage parseFromRandomBytes(byte[] randomBytes) {
        if (!hasValidHeader(randomBytes)) {
            return null;
        }
        int payloadLength = randomBytes.length - HEADER_LENGTH;
        NativeByteBuffer buffer = null;
        try {
            buffer = new NativeByteBuffer(payloadLength);
            buffer.writeBytes(randomBytes, HEADER_LENGTH, payloadLength);
            buffer.position(0);

            int readConstructor = buffer.readInt32(true);
            if (readConstructor != constructor) {
                return null;
            }
            long randomId = buffer.readInt64(true);
            Vector<TLRPC.BotCommand> vector = Vector.TLDeserialize(
                    buffer,
                    buffer.readInt32(true),
                    true,
                    TLRPC.BotCommand::TLdeserialize
            );
            if (vector == null) {
                return null;
            }

            SecretBotCommandsServiceMessage message = new SecretBotCommandsServiceMessage();
            message.random_id = randomId;
            message.commands = vector.objects;
            return message;
        } catch (Exception e) {
            PartisanLog.e("Failed to parse secret bot commands", e);
            return null;
        } finally {
            if (buffer != null) {
                buffer.reuse();
            }
        }
    }

    private static boolean hasValidHeader(byte[] randomBytes) {
        if (randomBytes == null || randomBytes.length < HEADER_LENGTH + 4) {
            return false;
        }
        for (int i = 0; i < MAGIC.length; i++) {
            if (randomBytes[RANDOM_PREFIX_LENGTH + i] != MAGIC[i]) {
                return false;
            }
        }
        return randomBytes[RANDOM_PREFIX_LENGTH + MAGIC.length] == VERSION;
    }
}
