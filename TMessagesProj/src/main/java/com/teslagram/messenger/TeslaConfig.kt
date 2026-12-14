/*
 TeslaGram — a fork of exteraGram (https://github.com/exteraSquad/exteraGram).
 Licensed under the GNU GPL v. 3 or later.
*/

@file:JvmName("TeslaConfig")

package com.teslagram.messenger

import com.exteragram.messenger.config.BooleanPref
import com.exteragram.messenger.config.IntegerPref
import com.exteragram.messenger.config.StringPref
import com.exteragram.messenger.config.StringSetPref

// All TeslaGram settings live in exteraGram's preference file, prefixed with "tg".
// Being registered there, they are also included in exteraGram's settings backup.

// ---- Visual ----
/** 0 = Android (default), 1 = iPhone */
var tgInterfaceStyle by IntegerPref(0)
/** Custom chat list title, used when exteraGram's titleText == TITLE_CUSTOM */
var tgCustomTitle by StringPref("")

// ---- Ghost mode ----
var tgGhostNoReadMessages by BooleanPref(false)
var tgGhostNoReadStories by BooleanPref(false)
var tgGhostNoOnline by BooleanPref(false)
var tgGhostNoTyping by BooleanPref(false)
var tgGhostAutoOffline by BooleanPref(false)
var tgGhostReadOnActions by BooleanPref(false)
var tgGhostScheduledSend by BooleanPref(false)
/** 0 = never, 1 = while ghost mode is on, 2 = always */
var tgGhostSilentMode by IntegerPref(0)
var tgGhostStoryPrompt by BooleanPref(true)
var tgGhostStatusInHeader by BooleanPref(false)
/** Ghost options that were on before the header button switched ghost mode off (bit mask) */
var tgGhostLastMask by IntegerPref(0)

// ---- Spy ----
var tgSpySaveDeleted by BooleanPref(true)
var tgSpySaveEdits by BooleanPref(true)
var tgSpySaveAttachments by BooleanPref(true)
/** Attachment storage limit in MB, 0 = unlimited */
var tgSpyAttachmentsLimitMb by IntegerPref(0)
var tgSpySaveReadDate by BooleanPref(true)
var tgSpySaveLastOnline by BooleanPref(false)
var tgSpyReplyToDeletedWarning by BooleanPref(true)

// ---- Customization ----
var tgDeletedSemiTransparent by BooleanPref(true)
/** index in DeletedMark.ICONS */
var tgDeletedMarkIcon by IntegerPref(0)
/** index in DeletedMark.COLORS */
var tgDeletedMarkColor by IntegerPref(1)

/** Hide everyone's stories (except tgStoriesAlwaysShow) */
var tgHideStories by BooleanPref(false)
/** Dialog ids whose stories stay visible while tgHideStories is on */
var tgStoriesAlwaysShow by StringSetPref(emptySet())
/** Dialog ids whose stories are hidden while tgHideStories is off */
var tgStoriesNeverShow by StringSetPref(emptySet())
var tgHideGroupStories by BooleanPref(false)

var tgArchivePasscodeEnabled by BooleanPref(false)
var tgArchivePasscodeHash by StringPref("")
var tgArchiveUseBiometrics by BooleanPref(true)
var tgArchiveHidden by BooleanPref(false)
var tgArchiveSecretLongPress by BooleanPref(true)
var tgArchiveSecretTaps by BooleanPref(true)
var tgArchiveSecretWord by StringPref("")

// ---- Useful functions ----
var tgBackgroundWork by BooleanPref(false)
var tgLocalPremium by BooleanPref(false)
var tgDisableAds by BooleanPref(true)

// ---- Stickers ----
var tgLocalFavoriteStickers by StringPref("")
