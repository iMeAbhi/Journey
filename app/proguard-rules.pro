# Existing backups and on-device JSON use the original property and enum names.
-keepclassmembers class app.journeys.** {
    !static !transient <fields>;
}
-keepclassmembers enum app.journeys.** {
    <fields>;
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
