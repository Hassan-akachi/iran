package com.iran.gedcom;

/** A small, deliberately messy export, like real ones from Ancestry, MyHeritage or Gramps. */
final class SampleGedcom {

    private SampleGedcom() {}

    static final String TEXT = String.join("\r\n",
            "﻿0 HEAD",
            "1 SOUR Gramps",
            "1 GEDC",
            "2 VERS 5.5.1",
            "1 CHAR UTF-8",
            "0 @I1@ INDI",
            "1 NAME Adéwálé Olúṣẹ́gun /Ògúnlèyé/",
            "2 NICK Baba Agba",
            "1 SEX M",
            "1 BIRT",
            "2 DATE ABT 1931",
            "2 PLAC Abẹ́òkúta, Ogun, Nigeria",
            "1 DEAT",
            "2 DATE 3 FEB 2009",
            "2 PLAC Lagos",
            "1 OCCU Headmaster",
            "1 NOTE Taught at the same school for thirty",
            "2 CONC  years.",
            "2 CONT Loved highlife music.",
            "1 FAMS @F1@",
            "0 @I2@ INDI",
            "1 NAME Àbíkẹ́ /Adébáyọ̀/",
            "2 _MARNM Ògúnlèyé",
            "1 SEX F",
            "1 BIRT",
            "2 DATE 12 MAR 1935",
            "1 DEAT Y",
            "1 FAMS @F1@",
            "0 @I3@ INDI",
            "1 NAME Olúṣẹ́gun /Ògúnlèyé/",
            "1 SEX M",
            "1 BIRT",
            "2 DATE 31 FEB 1960",          // impossible date: kept as text
            "1 FAMC @F1@",
            "0 @I4@ INDI",
            "1 NAME /Ògúnlèyé/",            // no given name
            "1 SEX U",
            "1 FAMC @F1@",
            "this line is garbage",
            "0 @F1@ FAM",
            "1 HUSB @I1@",
            "1 WIFE @I2@",
            "1 MARR",
            "2 DATE 20 DEC 1958",
            "1 CHIL @I3@",
            "1 CHIL @I4@",
            "1 CHIL @I3@",                 // listed twice
            "1 CHIL @I99@",                // missing person
            "0 @F2@ FAM",                  // makes I3 the parent of his own father: a cycle
            "1 HUSB @I3@",
            "1 CHIL @I1@",
            "0 TRLR",
            "");
}
