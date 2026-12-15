package com.animeartshop.service.mail;

import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;

/** Email HTML. Inline styles so it looks right in Gmail, Outlook and phone mail apps. */
public final class EmailTemplates {
    private EmailTemplates() {}

    public record Email(String subject, String html, String text) {}

    public record LinkLine(String title, String ref, String tierLabel, String url, String expiresText) {}

    public static String esc(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    public static String peso(int amount) {
        return "&#8369;" + NumberFormat.getIntegerInstance(Locale.US).format(amount);
    }

    private static String layout(String shopName, String title, String body) {
        return """
            <!DOCTYPE html><html><body style="margin:0;padding:0;background:#faf7ff;font-family:Arial,Helvetica,sans-serif;color:#241f3a;">
            <table width="100%%" cellpadding="0" cellspacing="0" style="background:#faf7ff;padding:24px 12px;"><tr><td align="center">
              <table width="100%%" cellpadding="0" cellspacing="0" style="max-width:560px;background:#ffffff;border:1px solid #e7e1f5;border-radius:14px;">
                <tr><td style="padding:22px 26px 0;font-size:18px;font-weight:bold;"><span style="color:#ff5fa2;">&#10022;</span> %s</td></tr>
                <tr><td style="padding:10px 26px 26px;">
                  <h1 style="font-size:22px;margin:8px 0 12px;">%s</h1>
                  %s
                </td></tr>
              </table>
              <p style="font-size:12px;color:#6f6a86;margin:16px 0 0;">You're getting this because you ordered from %s.</p>
            </td></tr></table></body></html>""".formatted(esc(shopName), esc(title), body, esc(shopName));
    }

    private static String button(String url, String label) {
        return "<a href=\"" + esc(url) + "\" style=\"display:inline-block;background:#7c4dff;color:#ffffff;text-decoration:none;"
             + "font-weight:bold;padding:13px 26px;border-radius:999px;font-size:16px;\">" + esc(label) + "</a>";
    }

    public static Email download(String shopName, String designTitle, String tierLabel, String ref, int amount,
                                 String url, String expiresText, List<String> fileLabels, String findUrl) {
        String subject = "Your download: " + designTitle + " (" + ref + ")";
        StringBuilder list = new StringBuilder();
        for (String l : fileLabels) list.append("<li style=\"margin:3px 0;\">").append(esc(l)).append("</li>");
        String row = "<tr><td style=\"padding:9px 12px;color:#6f6a86;%s\">%s</td><td style=\"padding:9px 12px;text-align:right;%s\">%s</td></tr>";
        String sep = "border-top:1px dashed #e7e1f5;";
        String body = """
            <p style="margin:0 0 14px;line-height:1.5;">Your payment for <strong>%s</strong> (%s) is confirmed.</p>
            <p style="margin:0 0 20px;">%s</p>
            <table cellpadding="0" cellspacing="0" style="width:100%%;border:1px solid #e7e1f5;border-radius:10px;font-size:14px;margin-bottom:16px;">%s%s%s</table>
            <p style="margin:0 0 4px;font-size:14px;"><strong>Included in your pack:</strong></p>
            <ul style="margin:0 0 16px;padding-left:20px;font-size:14px;">%s<li style="margin:3px 0;">License (LICENSE.txt)</li></ul>
            <p style="font-size:13px;color:#6f6a86;line-height:1.5;margin:0;">Keep this email. Lost the link or it expired? Go to
              <a href="%s" style="color:#7c4dff;">Find my order</a> and enter your email and order code <strong>%s</strong>.</p>
            """.formatted(esc(designTitle), esc(tierLabel), button(url, "Download your files"),
                row.formatted("", "Order code", "", "<strong>" + esc(ref) + "</strong>"),
                row.formatted(sep, "Amount", sep, peso(amount)),
                row.formatted(sep, "Link works until", sep, esc(expiresText)),
                list, esc(findUrl), esc(ref));
        String text = """
            Thank you! Your payment for "%s" (%s) is confirmed.

            Download your files: %s
            Order code: %s
            Link works until: %s

            Lost the link? Go to %s and enter your email and order code.""".formatted(
                designTitle, tierLabel, url, ref, expiresText, findUrl);
        return new Email(subject, layout(shopName, "Thank you! Your files are ready", body), text);
    }

    public static Email lookup(String shopName, List<LinkLine> links, String findUrl) {
        String subject = "Your " + shopName + " download links";
        StringBuilder rows = new StringBuilder();
        StringBuilder text = new StringBuilder("Your download links:\n\n");
        for (LinkLine l : links) {
            rows.append("""
                <tr><td style="padding:12px;border-top:1px solid #e7e1f5;"><strong>%s</strong><br>
                  <span style="font-size:13px;color:#6f6a86;">%s · %s · works until %s</span></td>
                <td style="padding:12px;border-top:1px solid #e7e1f5;text-align:right;">
                  <a href="%s" style="color:#7c4dff;font-weight:bold;">Download</a></td></tr>
                """.formatted(esc(l.title()), esc(l.ref()), esc(l.tierLabel()), esc(l.expiresText()), esc(l.url())));
            text.append(l.title()).append(" (").append(l.ref()).append("): ").append(l.url())
                .append("  (works until ").append(l.expiresText()).append(")\n");
        }
        text.append("\nFind my order: ").append(findUrl);
        String body = """
            <p style="margin:0 0 14px;line-height:1.5;">Someone (hopefully you) asked for the download links for this email address.</p>
            <table cellpadding="0" cellspacing="0" style="width:100%%;border:1px solid #e7e1f5;border-radius:10px;font-size:14px;margin-bottom:16px;">%s</table>
            <p style="font-size:13px;color:#6f6a86;margin:0;">Didn't ask for this? You can ignore this email. Your files are safe.</p>
            """.formatted(rows);
        return new Email(subject, layout(shopName, "Here are your download links", body), text.toString());
    }
}
