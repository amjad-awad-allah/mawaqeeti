# Gson fills these by the names of their fields, from the internet and from the stored times.
# A stored time must stay readable after an update, so the names may never change.
-keep class com.amjad.mawaqeeti.data.model.AladhanResponse { *; }
-keep class com.amjad.mawaqeeti.data.model.PrayerData { *; }
-keep class com.amjad.mawaqeeti.data.model.Timings { *; }
-keep class com.amjad.mawaqeeti.data.model.StoredDay { *; }
-keep class com.amjad.mawaqeeti.data.remote.InternetLocation { *; }

# Readable crash reports in the Play Console
-keepattributes SourceFile,LineNumberTable
