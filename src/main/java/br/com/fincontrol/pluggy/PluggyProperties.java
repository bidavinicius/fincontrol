package br.com.fincontrol.pluggy;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

@Component
public class PluggyProperties {
    private final String clientId;
    private final String clientSecret;
    private final String itemIds;

    public PluggyProperties(@Value("${PLUGGY_CLIENT_ID:}") String clientId,
                            @Value("${PLUGGY_CLIENT_SECRET:}") String clientSecret,
                            @Value("${PLUGGY_ITEM_IDS:}") String itemIds) {
        this.clientId = clientId.trim();
        this.clientSecret = clientSecret.trim();
        this.itemIds = itemIds.trim();
    }

    public boolean configured() { return !clientId.isBlank() && !clientSecret.isBlank() && !itemIds.isBlank(); }
    String clientId() { return clientId; }
    String clientSecret() { return clientSecret; }
    List<String> itemIds() {
        if (!configured()) return List.of();
        try {
            return Arrays.stream(itemIds.split(",")).map(String::trim)
                    .map(UUID::fromString).map(UUID::toString).distinct().toList();
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("PLUGGY_ITEM_IDS deve conter UUIDs separados por vírgula.");
        }
    }
}
