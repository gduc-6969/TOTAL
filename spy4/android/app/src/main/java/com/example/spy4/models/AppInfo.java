package com.example.spy4.models;

import android.graphics.drawable.Drawable;

public class AppInfo {
    private String packageName;
    private String appName;
    private String version;
    private Drawable icon;
    private long installTime;
    private boolean isSystemApp;
    
    public AppInfo() {}
    
    public AppInfo(String packageName, String appName, String version, 
                   Drawable icon, long installTime, boolean isSystemApp) {
        this.packageName = packageName;
        this.appName = appName;
        this.version = version;
        this.icon = icon;
        this.installTime = installTime;
        this.isSystemApp = isSystemApp;
    }
    
    public String getPackageName() { return packageName; }
    public String getAppName() { return appName; }
    public String getVersion() { return version; }
    public Drawable getIcon() { return icon; }
    public long getInstallTime() { return installTime; }
    public boolean isSystemApp() { return isSystemApp; }
    
    public void setPackageName(String packageName) { this.packageName = packageName; }
    public void setAppName(String appName) { this.appName = appName; }
    public void setVersion(String version) { this.version = version; }
    public void setIcon(Drawable icon) { this.icon = icon; }
    public void setInstallTime(long installTime) { this.installTime = installTime; }
    public void setSystemApp(boolean systemApp) { isSystemApp = systemApp; }
    
    @Override
    public String toString() {
        return "AppInfo{" +
                "packageName='" + packageName + '\'' +
                ", appName='" + appName + '\'' +
                ", version='" + version + '\'' +
                ", installTime=" + installTime +
                ", isSystemApp=" + isSystemApp +
                '}';
    }
}