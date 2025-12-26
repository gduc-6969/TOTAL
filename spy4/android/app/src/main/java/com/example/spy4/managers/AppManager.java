package com.example.spy4.managers;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import com.example.spy4.models.AppInfo;
import java.util.ArrayList;
import java.util.List;

public class AppManager {
    private Context context;
    private PackageManager packageManager;
    
    public AppManager(Context context) {
        this.context = context;
        this.packageManager = context.getPackageManager();
    }
    
    public List<AppInfo> getAllInstalledApps() {
        List<AppInfo> appList = new ArrayList<>();
        
        try {
            List<PackageInfo> packages = packageManager.getInstalledPackages(PackageManager.GET_META_DATA);
            
            for (PackageInfo packageInfo : packages) {
                AppInfo appInfo = createAppInfo(packageInfo);
                if (appInfo != null) {
                    appList.add(appInfo);
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        
        return appList;
    }
    
    public List<AppInfo> getUserInstalledApps() {
        List<AppInfo> userAppList = new ArrayList<>();
        
        try {
            List<PackageInfo> packages = packageManager.getInstalledPackages(PackageManager.GET_META_DATA);
            
            for (PackageInfo packageInfo : packages) {
                if ((packageInfo.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) == 0) {
                    AppInfo appInfo = createAppInfo(packageInfo);
                    if (appInfo != null) {
                        userAppList.add(appInfo);
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        
        return userAppList;
    }
    
    public List<AppInfo> getSystemApps() {
        List<AppInfo> systemAppList = new ArrayList<>();
        
        try {
            List<PackageInfo> packages = packageManager.getInstalledPackages(PackageManager.GET_META_DATA);
            
            for (PackageInfo packageInfo : packages) {
                if ((packageInfo.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0) {
                    AppInfo appInfo = createAppInfo(packageInfo);
                    if (appInfo != null) {
                        systemAppList.add(appInfo);
                    }
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        
        return systemAppList;
    }
    
    private AppInfo createAppInfo(PackageInfo packageInfo) {
        try {
            String packageName = packageInfo.packageName;
            String appName = packageManager.getApplicationLabel(packageInfo.applicationInfo).toString();
            String version = packageInfo.versionName != null ? packageInfo.versionName : "Unknown";
            long installTime = packageInfo.firstInstallTime;
            boolean isSystemApp = (packageInfo.applicationInfo.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            
            AppInfo appInfo = new AppInfo(
                packageName,
                appName,
                version,
                packageManager.getApplicationIcon(packageInfo.applicationInfo),
                installTime,
                isSystemApp
            );
            
            return appInfo;
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }
    
    public AppInfo getAppInfoByPackage(String packageName) {
        try {
            PackageInfo packageInfo = packageManager.getPackageInfo(packageName, PackageManager.GET_META_DATA);
            return createAppInfo(packageInfo);
        } catch (PackageManager.NameNotFoundException e) {
            e.printStackTrace();
            return null;
        }
    }
}