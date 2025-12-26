package com.example.spy4.managers;

import android.content.Context;
import android.database.Cursor;
import android.provider.ContactsContract;
import android.util.Log;
import com.example.spy4.models.Contact;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class ContactManager {
    private static final String TAG = "ContactManager";
    private Context context;
    
    public ContactManager(Context context) {
        this.context = context;
    }
    
    public List<Contact> getAllContacts() {
        List<Contact> contacts = new ArrayList<>();
        Log.d(TAG, "Starting to retrieve contacts");
        
        try {
            String[] projection = {
                ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER,
                ContactsContract.CommonDataKinds.Phone.PHOTO_URI
            };
            
            Cursor cursor = context.getContentResolver().query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME + " ASC"
            );
            
            if (cursor != null) {
                Log.d(TAG, "Cursor is not null, count: " + cursor.getCount());
                
                while (cursor.moveToNext()) {
                    String contactId = cursor.getString(cursor.getColumnIndexOrThrow(
                        ContactsContract.CommonDataKinds.Phone.CONTACT_ID));
                    String name = cursor.getString(cursor.getColumnIndexOrThrow(
                        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME));
                    String phoneNumber = cursor.getString(cursor.getColumnIndexOrThrow(
                        ContactsContract.CommonDataKinds.Phone.NUMBER));
                    String photoUri = cursor.getString(cursor.getColumnIndexOrThrow(
                        ContactsContract.CommonDataKinds.Phone.PHOTO_URI));
                    
                    String email = getContactEmail(contactId);
                    
                    Contact contact = new Contact(
                        contactId,
                        name,
                        phoneNumber,
                        email,
                        photoUri
                    );
                    
                    contacts.add(contact);
                }
                cursor.close();
                Log.d(TAG, "Retrieved " + contacts.size() + " contacts");
            } else {
                Log.e(TAG, "Cursor is null - no access to contacts provider");
            }
        } catch (SecurityException e) {
            Log.e(TAG, "SecurityException: " + e.getMessage());
            e.printStackTrace();
        } catch (Exception e) {
            Log.e(TAG, "Exception: " + e.getMessage());
            e.printStackTrace();
        }
        
        return contacts;
    }
    
    private String getContactEmail(String contactId) {
        String email = null;
        
        try {
            String[] emailProjection = {
                ContactsContract.CommonDataKinds.Email.DATA
            };
            
            String emailSelection = ContactsContract.CommonDataKinds.Email.CONTACT_ID + " = ?";
            String[] emailSelectionArgs = {contactId};
            
            Cursor emailCursor = context.getContentResolver().query(
                ContactsContract.CommonDataKinds.Email.CONTENT_URI,
                emailProjection,
                emailSelection,
                emailSelectionArgs,
                null
            );
            
            if (emailCursor != null && emailCursor.moveToFirst()) {
                email = emailCursor.getString(emailCursor.getColumnIndexOrThrow(
                    ContactsContract.CommonDataKinds.Email.DATA));
                emailCursor.close();
            }
        } catch (Exception e) {
            Log.e(TAG, "Error getting email for contact " + contactId + ": " + e.getMessage());
        }
        
        return email;
    }
    
    public List<Contact> searchContacts(String searchQuery) {
        List<Contact> allContacts = getAllContacts();
        List<Contact> matchingContacts = new ArrayList<>();
        
        if (searchQuery == null || searchQuery.trim().isEmpty()) {
            return allContacts;
        }
        
        String query = searchQuery.toLowerCase().trim();
        
        for (Contact contact : allContacts) {
            boolean nameMatch = contact.getName() != null && 
                              contact.getName().toLowerCase().contains(query);
            boolean phoneMatch = contact.getPhoneNumber() != null && 
                                contact.getPhoneNumber().contains(query);
            boolean emailMatch = contact.getEmail() != null && 
                                contact.getEmail().toLowerCase().contains(query);
            
            if (nameMatch || phoneMatch || emailMatch) {
                matchingContacts.add(contact);
            }
        }
        
        return matchingContacts;
    }
    
    public List<Contact> getContactsWithPhoneNumbers() {
        List<Contact> allContacts = getAllContacts();
        List<Contact> contactsWithNumbers = new ArrayList<>();
        
        for (Contact contact : allContacts) {
            if (contact.hasPhoneNumber()) {
                contactsWithNumbers.add(contact);
            }
        }
        
        return contactsWithNumbers;
    }
}