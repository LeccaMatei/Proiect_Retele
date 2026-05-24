package ro.ase.csie.common;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;


public class Message implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    public enum Type {
        REGISTER,
        UPDATE_LIST,
        QUERY_REQUEST,
        QUERY_EXECUTE,
        QUERY_RESPONSE,
        FINAL_RESPONSE,
        DISCONNECT
    }

    private Type type;
    private String senderName;
    private String senderIp;
    private String payload;
    private List<String> targets;
    private Map<String, String> aggregatedResults;

    public Message() {
        this.targets = new ArrayList<>();
        this.aggregatedResults = new HashMap<>();
    }

    public Message(Type type, String senderName, String senderIp, String payload) {
        this();
        this.type = type;
        this.senderName = senderName;
        this.senderIp = senderIp;
        this.payload = payload;
    }

    public static Message of(Type type, String senderName, String senderIp, String payload) {
        return new Message(type, senderName, senderIp, payload);
    }

    public Type getType() {
        return type;
    }

    public void setType(Type type) {
        this.type = type;
    }

    public String getSenderName() {
        return senderName;
    }

    public void setSenderName(String senderName) {
        this.senderName = senderName;
    }

    public String getSenderIp() {
        return senderIp;
    }

    public void setSenderIp(String senderIp) {
        this.senderIp = senderIp;
    }

    public String getPayload() {
        return payload;
    }

    public void setPayload(String payload) {
        this.payload = payload;
    }

    public List<String> getTargets() {
        return targets;
    }

    public void setTargets(List<String> targets) {
        this.targets = targets;
    }

    public Map<String, String> getAggregatedResults() {
        return aggregatedResults;
    }

    public void setAggregatedResults(Map<String, String> aggregatedResults) {
        this.aggregatedResults = aggregatedResults;
    }
}
