package com.iran.mail;

/** The payload of an email.send job. unsubscribeUrl (optional) becomes the List-Unsubscribe header. */
public record EmailMessage(String to, String subject, String html, String text, String unsubscribeUrl) {}
