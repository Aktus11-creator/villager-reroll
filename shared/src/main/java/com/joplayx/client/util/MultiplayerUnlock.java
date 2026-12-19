package com.joplayx.client.util;

import com.joplayx.client.config.RerollerConfig;
import net.minecraft.client.Minecraft;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.Locale;

/**
 * The human-like camera and steps are for singleplayer. On a server they need an unlock code,
 * handed out by the mod's maintainer once the server's owner has agreed. A code is a signature
 * over the server address and player name, so it only works for that server and that player.
 * Codes are made with tools/unlock-codes/UnlockCodes.java and the maintainer's private key.
 */
public final class MultiplayerUnlock {
    private static final String PUBLIC_KEY = "MCowBQYDK2VwAyEAWpQrSoOHq0xh3RxLCnrPxHxvJo5Gc883hSJV4Bom7OE=";
    private static String checkedFor;
    private static boolean unlocked;

    private MultiplayerUnlock() {}

    /** True if one of the saved codes unlocks the server the player is on now. */
    public static boolean unlocked(Minecraft mc) {
        var server = mc.getCurrentServer();
        if (server == null || server.ip == null) return false;
        String player = mc.getUser().getName();
        String codes = RerollerConfig.get().unlockCodes == null ? "" : RerollerConfig.get().unlockCodes;
        String key = server.ip + "\n" + player + "\n" + codes;
        if (!key.equals(checkedFor)) { checkedFor = key; unlocked = check(server.ip, player, codes); }
        return unlocked;
    }

    private static boolean check(String server, String player, String codes) {
        try {
            PublicKey key = KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(PUBLIC_KEY)));
            byte[] message = message(server, player).getBytes(StandardCharsets.UTF_8);
            for (String code : codes.split("[\\s,;]+")) {
                if (!code.startsWith("VR1-")) continue;
                try {
                    var sig = Signature.getInstance("Ed25519");
                    sig.initVerify(key);
                    sig.update(message);
                    if (sig.verify(Base64.getUrlDecoder().decode(code.substring(4)))) return true;
                } catch (IllegalArgumentException | java.security.SignatureException badCode) { /* not a valid code */ }
            }
        } catch (Exception e) {
            com.joplayx.VillagerReroll.LOGGER.warn("[Reroller] Could not check multiplayer unlock codes.", e);
        }
        return false;
    }

    // Must match UnlockCodes.java.
    static String message(String server, String player) {
        return "villager-reroll-unlock|v1|" + normalize(server) + "|" + player.trim().toLowerCase(Locale.ROOT);
    }

    static String normalize(String address) {
        String s = address.trim().toLowerCase(Locale.ROOT);
        if (s.endsWith(":25565")) s = s.substring(0, s.length() - 6);
        if (s.endsWith(".")) s = s.substring(0, s.length() - 1);
        return s;
    }
}
