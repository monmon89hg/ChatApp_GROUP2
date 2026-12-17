package vn.edu.hcmute.group2.chatapp.domain.call;

import com.google.firebase.Timestamp;

public class CallSession {

    private String callId;
    private String conversationId;
    private String callerUid;
    private String calleeUid;
    private String channelName;
    private String type;
    private String status;

    private Timestamp createdAt;
    private Timestamp answeredAt;
    private Timestamp endedAt;

    public CallSession() {
        // Required for Firestore
    }

    public String getCallId() {
        return callId;
    }

    public void setCallId(String callId) {
        this.callId = callId;
    }

    public String getConversationId() {
        return conversationId;
    }

    public void setConversationId(String conversationId) {
        this.conversationId = conversationId;
    }

    public String getCallerUid() {
        return callerUid;
    }

    public void setCallerUid(String callerUid) {
        this.callerUid = callerUid;
    }

    public String getCalleeUid() {
        return calleeUid;
    }

    public void setCalleeUid(String calleeUid) {
        this.calleeUid = calleeUid;
    }

    public String getChannelName() {
        return channelName;
    }

    public void setChannelName(String channelName) {
        this.channelName = channelName;
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public Timestamp getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Timestamp createdAt) {
        this.createdAt = createdAt;
    }

    public Timestamp getAnsweredAt() {
        return answeredAt;
    }

    public void setAnsweredAt(Timestamp answeredAt) {
        this.answeredAt = answeredAt;
    }

    public Timestamp getEndedAt() {
        return endedAt;
    }

    public void setEndedAt(Timestamp endedAt) {
        this.endedAt = endedAt;
    }
}
