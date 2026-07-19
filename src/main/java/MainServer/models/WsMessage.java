package MainServer.models;

import com.fasterxml.jackson.databind.JsonNode;

public class WsMessage {
    private String type;
    private JsonNode data;

    public WsMessage() {}

    public WsMessage(String type, JsonNode data) {
        this.type = type;
        this.data = data;
    }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public JsonNode getData() { return data; }
    public void setData(JsonNode data) { this.data = data; }
}
