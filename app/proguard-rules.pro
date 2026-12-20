# ClearRupee v1 ProGuard / R8 rules
-keep class com.clearrupee.app.data.local.** { *; }
-keep class com.clearrupee.app.domain.model.** { *; }

# JavaMail / Android Mail IMAP support
-keep class javax.mail.** { *; }
-keep class com.sun.mail.** { *; }
-keep class com.sun.activation.** { *; }
-dontwarn javax.mail.**
-dontwarn com.sun.mail.**
-dontwarn java.awt.**
