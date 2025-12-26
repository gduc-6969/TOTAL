package com.example.spy4.models;

public class Contact {
    private String id;
    private String name;
    private String phoneNumber;
    private String email;
    private String photoUri;
    private boolean hasPhoneNumber;
    
    public Contact() {}
    
    public Contact(String id, String name, String phoneNumber, String email, String photoUri) {
        this.id = id;
        this.name = name;
        this.phoneNumber = phoneNumber;
        this.email = email;
        this.photoUri = photoUri;
        this.hasPhoneNumber = phoneNumber != null && !phoneNumber.trim().isEmpty();
    }
    
    public String getId() { return id; }
    public String getName() { return name; }
    public String getPhoneNumber() { return phoneNumber; }
    public String getEmail() { return email; }
    public String getPhotoUri() { return photoUri; }
    public boolean hasPhoneNumber() { return hasPhoneNumber; }
    
    public void setId(String id) { this.id = id; }
    public void setName(String name) { this.name = name; }
    public void setPhoneNumber(String phoneNumber) { 
        this.phoneNumber = phoneNumber; 
        this.hasPhoneNumber = phoneNumber != null && !phoneNumber.trim().isEmpty();
    }
    public void setEmail(String email) { this.email = email; }
    public void setPhotoUri(String photoUri) { this.photoUri = photoUri; }
    
    public String getDisplayName() {
        if (name != null && !name.trim().isEmpty()) {
            return name;
        }
        if (phoneNumber != null && !phoneNumber.trim().isEmpty()) {
            return phoneNumber;
        }
        return "Unknown Contact";
    }
    
    @Override
    public String toString() {
        return "Contact{" +
                "id='" + id + '\'' +
                ", name='" + name + '\'' +
                ", phoneNumber='" + phoneNumber + '\'' +
                ", email='" + email + '\'' +
                ", photoUri='" + photoUri + '\'' +
                ", hasPhoneNumber=" + hasPhoneNumber +
                '}';
    }
}