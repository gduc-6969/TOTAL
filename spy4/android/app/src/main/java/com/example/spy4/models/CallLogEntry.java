package com.example.spy4.models;

import java.util.Date;

public class CallLogEntry {
    private String number;
    private String name;
    private Date date;
    private long duration;
    private int callType;
    
    public CallLogEntry() {}
    
    public CallLogEntry(String number, String name, Date date, long duration, int callType) {
        this.number = number;
        this.name = name;
        this.date = date;
        this.duration = duration;
        this.callType = callType;
    }
    
    public String getNumber() { return number; }
    public String getName() { return name; }
    public Date getDate() { return date; }
    public long getDuration() { return duration; }
    public int getCallType() { return callType; }
    
    public void setNumber(String number) { this.number = number; }
    public void setName(String name) { this.name = name; }
    public void setDate(Date date) { this.date = date; }
    public void setDuration(long duration) { this.duration = duration; }
    public void setCallType(int callType) { this.callType = callType; }
    
    public String getCallTypeString() {
        switch (callType) {
            case 1: return "Incoming";
            case 2: return "Outgoing";
            case 3: return "Missed";
            default: return "Unknown";
        }
    }
    
    @Override
    public String toString() {
        return "CallLogEntry{" +
                "number='" + number + '\'' +
                ", name='" + name + '\'' +
                ", date=" + date +
                ", duration=" + duration +
                ", callType=" + callType +
                '}';
    }
}