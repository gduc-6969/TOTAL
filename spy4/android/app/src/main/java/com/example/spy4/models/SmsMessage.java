package com.example.spy4.models;

import java.util.Date;

public class SmsMessage {
    private String address;
    private String body;
    private Date date;
    private int type;
    private String threadId;
    
    public SmsMessage() {}
    
    public SmsMessage(String address, String body, Date date, int type, String threadId) {
        this.address = address;
        this.body = body;
        this.date = date;
        this.type = type;
        this.threadId = threadId;
    }
    
    public String getAddress() { return address; }
    public String getBody() { return body; }
    public Date getDate() { return date; }
    public int getType() { return type; }
    public String getThreadId() { return threadId; }
    
    public void setAddress(String address) { this.address = address; }
    public void setBody(String body) { this.body = body; }
    public void setDate(Date date) { this.date = date; }
    public void setType(int type) { this.type = type; }
    public void setThreadId(String threadId) { this.threadId = threadId; }
    
    @Override
    public String toString() {
        return "SmsMessage{" +
                "address='" + address + '\'' +
                ", body='" + body + '\'' +
                ", date=" + date +
                ", type=" + type +
                ", threadId='" + threadId + '\'' +
                '}';
    }
}