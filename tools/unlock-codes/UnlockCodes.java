import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Base64;
import java.util.Locale;

/**
 * Makes multiplayer unlock codes for the human-like camera and steps.
 * Only give a code out once the server's owner has agreed.
 *
 *   java tools/unlock-codes/UnlockCodes.java keygen
 *       Makes your key pair (once). Prints the public key to paste into MultiplayerUnlock.java.
 *   java tools/unlock-codes/UnlockCodes.java sign <server address> <player name>
 *       Prints a code that works only for that server and that player.
 *
 * The private key lives in %USERPROFILE%\.villager-reroll-unlock\private.key, outside the repo.
 * Never commit or share it: anyone who has it can make codes. Back it up; if it's lost,
 * old codes keep working but new ones need a new key and a new mod build.
 */
public class UnlockCodes {
    static final Path KEY = Path.of(System.getProperty("user.home"), ".villager-reroll-unlock", "private.key");

    public static void main(String[] args) throws Exception {
        if (args.length == 1 && args[0].equals("keygen")) keygen();
        else if (args.length == 3 && args[0].equals("sign")) sign(args[1], args[2]);
        else {
            System.out.println("Usage: keygen | sign <server address> <player name>");
            System.exit(1);
        }
    }

    static void keygen() throws Exception {
        if (Files.exists(KEY)) {
            System.out.println("A private key already exists at " + KEY + ". Delete it first if you really want a new one.");
            System.exit(1);
        }
        var pair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        Files.createDirectories(KEY.getParent());
        Files.writeString(KEY, Base64.getEncoder().encodeToString(pair.getPrivate().getEncoded()));
        System.out.println("Private key saved to " + KEY);
        System.out.println("Public key: " + Base64.getEncoder().encodeToString(pair.getPublic().getEncoded()));
    }

    static void sign(String server, String player) throws Exception {
        var bytes = Base64.getDecoder().decode(Files.readString(KEY).trim());
        var key = KeyFactory.getInstance("Ed25519").generatePrivate(new PKCS8EncodedKeySpec(bytes));
        var sig = Signature.getInstance("Ed25519");
        sig.initSign(key);
        sig.update(message(server, player).getBytes(StandardCharsets.UTF_8));
        System.out.println("Server: " + normalize(server) + "   Player: " + player.toLowerCase(Locale.ROOT));
        System.out.println("Code:   VR1-" + Base64.getUrlEncoder().withoutPadding().encodeToString(sig.sign()));
    }

    // Must match MultiplayerUnlock in the mod.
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
