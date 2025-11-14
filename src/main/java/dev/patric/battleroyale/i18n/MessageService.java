package dev.patric.battleroyale.i18n;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.util.Map;

public class MessageService {
    private final JavaPlugin plugin;
    private final MiniMessage mm = MiniMessage.miniMessage();
    private final LegacyComponentSerializer legacy = LegacyComponentSerializer.legacySection();
    private YamlConfiguration messages;

    public MessageService(JavaPlugin plugin) {
        this.plugin = plugin;
        File f = new File(plugin.getDataFolder(), "messages.yml");
        if (!f.exists()) plugin.saveResource("messages.yml", false);
        reload();
    }

    public void reload() {
        messages = YamlConfiguration.loadConfiguration(new File(plugin.getDataFolder(), "messages.yml"));
    }

    public Component format(String key, Map<String, String> placeholders) {
        String prefix = messages.getString("prefix", "");
        String raw = messages.getString(key, key);
        if (placeholders != null) {
            for (var e : placeholders.entrySet()) raw = raw.replace("<"+e.getKey()+">", String.valueOf(e.getValue()));
        }
        return mm.deserialize(prefix + raw);
    }

    public void send(CommandSender sender, String key, Map<String, String> placeholders) {
        sender.sendMessage(format(key, placeholders));
    }

    public void send(CommandSender sender, String key) { send(sender, key, Map.of()); }

    public Component mini(String key) { return mini(key, Map.of()); }
    public Component mini(String key, Map<String, String> placeholders) {
        String raw = messages.getString(key, key);
        if (placeholders != null) {
            for (var e : placeholders.entrySet()) raw = raw.replace("<"+e.getKey()+">", String.valueOf(e.getValue()));
        }
        return mm.deserialize(raw);
    }

    public String legacy(String key) { return legacy(key, Map.of()); }
    public String legacy(String key, Map<String, String> placeholders) {
        return legacy.serialize(mini(key, placeholders));
    }
}
