/* Generated from specs/001-mandatsverwaltung/contracts/openapi.yaml by
 * scripts/generate-api.mjs. Do not edit; run `npm run generate:api`. */

export interface paths {
    "/api/auth/session": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Anmeldestand abfragen, CSRF-Cookie setzen und Sitzung bei Aktivität verlängern */
        get: operations["getSession"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/auth/login": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Erster Faktor (Passwort oder Startpasswort) */
        post: operations["login"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/auth/initial-password": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Startpasswort ersetzen (nur im Schritt PASSWORD_CHANGE) */
        post: operations["setInitialPassword"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/auth/recovery-codes": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Ersatzcodes bei Erstanmeldung oder Kontoanlage erzeugen (nach dem ersten Passkey) */
        post: operations["createInitialRecoveryCodes"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/auth/recovery-codes/acknowledge": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Sicherung bestätigen; Konto wird ACTIVE, Anmeldung vollständig
         * @description Erstanmeldung (PASSKEY_ENROLLMENT): Konto wird ACTIVE. Kontoanlage (REGISTRATION_PASSKEY,
         *     002): schließt die Kontoanlage ab; Ergebnis AWAITING_APPROVAL, bei Einrichtungscode
         *     AUTHENTICATED mit Rolle ADMINISTRATOR.
         */
        post: operations["acknowledgeRecoveryCodes"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/auth/recovery-code": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Ersatzcode statt Passkey als zweiten Faktor verwenden */
        post: operations["useRecoveryCode"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/auth/logout": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        post: operations["logout"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/account/reauthentication": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Erneute Anmeldung beginnen; der zweite Faktor folgt über /login/webauthn oder /api/auth/recovery-code
         * @description 401 mit LOGIN_FAILED bei falschem Passwort oder während einer Wartezeit; die Sitzung bleibt bestehen. Änderungen an Passwort, Passkeys und Ersatzcodes verlangen danach den zweiten Faktor (5 Minuten gültig), das Beenden von Sitzungen nur das Passwort (5 Minuten gültig); sonst 403 REAUTHENTICATION_REQUIRED.
         */
        post: operations["reauthenticate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/account/password": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        /** Passwort ändern (erneute Anmeldung mit beiden Faktoren, höchstens 5 Minuten alt) */
        put: operations["changePassword"];
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/account/passkeys": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get: operations["listPasskeys"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/account/recovery-codes": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Neue Ersatzcodes (erneute Anmeldung mit beiden Faktoren) */
        post: operations["regenerateRecoveryCodes"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/account/sessions": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get: operations["listSessions"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/account/sessions/{sessionRef}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        post?: never;
        /** Eine eigene Sitzung beenden (erneute Bestätigung mit mindestens einem Faktor) */
        delete: operations["terminateSession"];
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/account/sessions/terminate-others": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Alle anderen eigenen Sitzungen beenden (erneute Bestätigung mit mindestens einem Faktor) */
        post: operations["terminateOtherSessions"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/webauthn/authenticate/options": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Challenge für die Anmeldung mit Passkey (nur nach angenommenem Passwort) */
        post: operations["passkeyAssertionOptions"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/login/webauthn": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Passkey als zweiten Faktor oder zur erneuten Anmeldung prüfen
         * @description Der Passkey muss zum bereits angemeldeten Konto gehören. Ohne Passwortschritt kein Zugriff.
         */
        post: operations["passkeyLogin"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/webauthn/register/options": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Challenge für die Registrierung (Erstanmeldung oder erneute Anmeldung mit beiden Faktoren) */
        post: operations["passkeyCreationOptions"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/webauthn/register": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        post: operations["registerPasskey"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/webauthn/register/{credentialId}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        post?: never;
        /** Eigenen Passkey entfernen (erneute Anmeldung mit beiden Faktoren) */
        delete: operations["removePasskey"];
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/account/notice/acknowledgement": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Hinweis auf die Entsperrung quittieren (FR-009; Schritt AUTHENTICATED) */
        post: operations["acknowledgeNotice"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/account/access-history": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Letzte Neueinrichtung und letzter Sperrzeitraum des eigenen Kontos (FR-020; Schritt AUTHENTICATED oder AWAITING_APPROVAL) */
        get: operations["getAccessHistory"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/registration/invitation": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Einladungs- oder Einrichtungscode prüfen und Kontoanlage beginnen (Schritt ANONYMOUS)
         * @description Der Code bleibt bis zum Abschluss gültig. Neue Sitzungs-ID; Frist 60 Minuten (FR-012).
         *     Gibt die vom System vergebene Benutzerkennung zurück.
         */
        post: operations["redeemInvitation"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/registration/password": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Eigenes Passwort festlegen (Schritt REGISTRATION_PASSWORD) */
        post: operations["setRegistrationPassword"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/registration": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        post?: never;
        /** Kontoanlage abbrechen; vorläufige Angaben werden sofort entfernt, Code bleibt gültig */
        delete: operations["abortRegistration"];
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/reset/code": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Benutzerkennung und Rücksetzcode prüfen, Neueinrichtung beginnen (Schritt ANONYMOUS)
         * @description Der Code bleibt bis zum Abschluss gültig. Neue Sitzungs-ID; Frist 60 Minuten (FR-013).
         *     Wartezeiten und Obergrenze gemeinsam mit der Code-Eingabe der Kontoanlage (FR-012).
         */
        post: operations["redeemResetCode"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/reset/password": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Neues Passwort festlegen (Schritt RESET_PASSWORD) */
        post: operations["setResetPassword"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/reset": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        post?: never;
        /** Neueinrichtung abbrechen; Konto bleibt RESET_PENDING, Code bleibt gültig */
        delete: operations["abortReset"];
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/invitations": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Offene Codes ohne Wert (FR-006) */
        get: operations["listOpenInvitations"];
        put?: never;
        /** Code erzeugen; der Wert steht nur in dieser Antwort (FR-003) */
        post: operations["createInvitation"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/invitations/{invitationId}/revocation": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                invitationId: string;
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Offenen Code widerrufen */
        post: operations["revokeInvitation"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/pending-accounts": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Konten mit ausstehender Freigabe (FR-015) */
        get: operations["listPendingAccounts"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/pending-accounts/{accountId}/approval": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                accountId: string;
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Konto freischalten (FR-016) */
        post: operations["approveAccount"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/pending-accounts/{accountId}/rejection": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                accountId: string;
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Konto ablehnen (FR-017) */
        post: operations["rejectAccount"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/trusted-person/details": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Eigene Angaben der Vertrauensperson (023 FR-001); nie die eines anderen Kontos
         * @description Ohne gespeicherte Angaben sind alle Felder null, complete ist false und version 0.
         *     409 DETAILS_UNREADABLE, wenn sich die gespeicherten Angaben nicht entschlüsseln lassen
         *     (023 FR-011; Sicherheitsereignis TRUSTED_PERSON_DETAILS_UNREADABLE, keine Inhalte).
         */
        get: operations["getTrustedPersonDetails"];
        /**
         * Eigene Angaben speichern (023 FR-001 bis FR-010)
         * @description Feldfehler nach 023 data-model.md (REQUIRED, INVALID_CHARACTERS, LENGTH, FORMAT, INCOMPLETE und
         *     die Codes der IBAN-Prüfung aus 007). Jede Änderung der Bankverbindung (hinzufügen, Kontoinhaber
         *     oder IBAN ändern, entfernen) verlangt eine erneute Anmeldung ≤ 5 min und schreibt das
         *     Sicherheitsereignis TRUSTED_PERSON_BANK_ACCOUNT_CHANGED ohne IBAN und Kontoinhaber (FR-006).
         *     Eintrag im Änderungsprotokoll mit verschlüsselten Werten, IBAN gekürzt (FR-009). Höchstens 60
         *     Speichervorgänge je Stunde und Konto (FR-010).
         */
        put: operations["changeTrustedPersonDetails"];
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/trusted-person/output-profiles": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Eigene Druck- und PDF-Profile (036 FR-001); nie die eines anderen Kontos
         * @description Je Liste zuerst die vorgegebenen, danach die eigenen Profile in der Reihenfolge der Anlage. Ohne
         *     gespeicherte Profile version 0, nur die vorgegebenen, und das erste ist Favorit.
         */
        get: operations["getOutputProfiles"];
        /**
         * Eigene Druck- und PDF-Profile speichern (036 FR-003 bis FR-005, FR-032, FR-033)
         * @description Ersetzt beide Listen. Feldfehler nach 036 data-model.md (REQUIRED, LENGTH, INVALID_CHARACTERS,
         *     DUPLICATE, TOO_MANY, NOT_ALLOWED, RANGE). Höchstens 60 Speichervorgänge je Stunde und Konto.
         */
        put: operations["changeOutputProfiles"];
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/legacy-import/status": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Ob die Übernahme aus dem Altsystem verfügbar ist (024 FR-001) */
        get: operations["getLegacyImportStatus"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/legacy-import/preview": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Vorschau je Datei eines Pakets oder einer einzelnen *.vera; speichert nichts (024 FR-003)
         * @description Die Art der Datei wird am Inhalt erkannt (ZIP-Signatur, sonst einzelne Datei). Feste Grenzen
         *     (FR-012): Anfrage 25 MB, je *.vera 2 MB entpackt, 500 Einträge, 200 MB entpackt, Verhältnis
         *     100. Prüft Einstellung, Briefkopf (021) und Angaben der Vertrauensperson (023) wie beim
         *     Anlegen. Höchstens 30 Vorschauen und Übernahmen je Stunde und Konto.
         */
        post: operations["previewLegacyImport"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/legacy-import": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Übernimmt die gewählten Dateien, je Datei eine eigene Transaktion (024 FR-005, FR-007, FR-010)
         * @description Dieselbe Datei wie in der Vorschau und je Eintrag eine Entscheidung; Einträge ohne
         *     Entscheidung werden übersprungen. Alle Prüfungen werden wiederholt. Übernommene Mandate
         *     entstehen mit offener Version 1 und dem Protokolleintrag IMPORTED; Ersetzen nur bei eigenem
         *     Mandat ohne abgeschlossene Version (Protokoll UPDATED). Sicherheitsereignis
         *     LEGACY_IMPORT_PERFORMED nur mit Zahlen.
         */
        post: operations["importLegacyFiles"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/drafts": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Alle Entwürfe des angemeldeten Kontos, neueste zuerst (025 FR-006) */
        get: operations["listDrafts"];
        /**
         * Legt den Entwurf des Formularziels an oder ersetzt ihn (025 FR-002, FR-003)
         * @description Ein Entwurf je Konto und Formularziel (Formular, Mandat, Objekt oder neu). Zustand danach
         *     OPEN; baseVersion bleibt bis zum nächsten saved beim Wert der ersten Sicherung (FR-008).
         *     Technische Prüfung gegen die Positivliste des Formulars, fachliche Regeln gelten nicht
         *     (FR-010). Höchstens 32 KB Klartext je Entwurf, 500 Entwürfe je Konto, 1.200 Sicherungen je
         *     Stunde und Konto; auch abgewiesene Sicherungen und abgewiesene Zugriffe auf Entwürfe zählen.
         *     Eine abgewiesene Prüfung erzeugt höchstens ein Ereignis INPUT_REJECTED je Konto, Formular und
         *     Stunde.
         */
        put: operations["saveDraft"];
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/drafts/count": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Anzahl der Entwürfe für Hinweis und Abmelden (025 FR-005, FR-014) */
        get: operations["countDrafts"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/drafts/{draftId}": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                draftId: components["schemas"]["RandomId"];
            };
            cookie?: never;
        };
        /** Entwurf mit entschlüsselten Werten (025 FR-004, FR-008) */
        get: operations["getDraft"];
        put?: never;
        post?: never;
        /** Löscht genau diesen Entwurf endgültig, ohne Protokolleintrag (025 FR-006, FR-017) */
        delete: operations["deleteDraft"];
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/drafts/{draftId}/saved": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                draftId: components["schemas"]["RandomId"];
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Formular erfolgreich gespeichert; Zustand SAVED, neues Objekt binden (025 FR-003, FR-007)
         * @description baseVersion wird auf die aktuelle version des Mandats gesetzt. Bei einem Entwurf für ein
         *     neues Objekt nennt der Körper das angelegte Mandat bzw. Objekt; der Server prüft, dass es dem
         *     Konto gehört, und bindet den Entwurf daran.
         */
        post: operations["markDraftSaved"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/trusted-person/details/history": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Vollständiger Verlauf der eigenen Angaben, neueste zuerst, seitenweise (023 FR-009, FR-011) */
        get: operations["getTrustedPersonDetailsHistory"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/accounts": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Freigeschaltete, gesperrte und auf ein Zurücksetzen wartende Konten mit Rollen und Zustand, ohne Zugangsdaten (002 FR-023, 003 FR-004) */
        get: operations["listAccounts"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/accounts/{accountId}/roles": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                accountId: string;
            };
            cookie?: never;
        };
        get?: never;
        /** Rollen eines freigeschalteten Kontos setzen (erneute Anmeldung ≤ 5 min); am eigenen Konto nur EXPORT und DIRECT_DEBIT (005 FR-018, 009 FR-003) */
        put: operations["changeRoles"];
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/accounts/{accountId}/lock": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                accountId: string;
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Konto sperren (erneute Anmeldung ≤ 5 min; FR-005 bis FR-008) */
        post: operations["lockAccount"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/accounts/{accountId}/unlock": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                accountId: string;
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Sperre aufheben (erneute Anmeldung ≤ 5 min; FR-009) */
        post: operations["unlockAccount"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/accounts/{accountId}/reset-code": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                accountId: string;
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Rücksetzcode erzeugen (erneute Anmeldung ≤ 5 min; FR-010, FR-011)
         * @description Setzt das Konto auf RESET_PENDING, beendet seine Sitzungen und ersetzt einen offenen
         *     Rücksetzcode desselben Kontos. Der Code steht nur in dieser Antwort.
         */
        post: operations["createResetCode"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/accounts/{accountId}/reset-code/revocation": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                accountId: string;
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Offenen oder abgelaufenen Rücksetzcode widerrufen (erneute Anmeldung ≤ 5 min); Konto kehrt zu den bisherigen Faktoren zurück (FR-001, FR-010) */
        post: operations["revokeResetCode"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/retention": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Übersicht für Administratoren */
        get: operations["getRetentionOverview"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/retention/holds": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Löschsperre setzen (004 FR-011, FR-011a)
         * @description Nimmt jede formal gültige Mandatsnummer an, ohne zu prüfen, ob es das Mandat gibt; die
         *     Antwort hängt nicht vom Mandatsbestand ab (US2 Szenario 5).
         */
        post: operations["setDeletionHold"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/retention/holds/{holdId}/lift": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description INSTANCE oder M-<Mandatsnummer> */
                holdId: components["parameters"]["HoldId"];
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Aufhebung ansetzen (wirksam frühestens nach 7 Tagen) */
        post: operations["requestHoldLift"];
        /** Angesetzte Aufhebung zurücknehmen */
        delete: operations["revokeHoldLift"];
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/retention/approvals/{approvalId}": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                approvalId: string;
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Löschlauf freigeben (004 FR-005a) */
        post: operations["approveRetentionRun"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/retention/restore/confirmation": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Löschsperren nach Wiederherstellung als aktuell bestätigen (004 FR-016) */
        post: operations["confirmHoldsAfterRestore"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Mandat anlegen; Zuständigkeit, Nummer und Summen setzt das System */
        post: operations["createMandate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Eigene Mandate, gefiltert und sortiert (028 FR-001, FR-005, FR-011)
         * @description Ändert nichts; POST nur, damit der Begriff nicht in der Adresse steht (028 FR-017). Jedes Wort
         *     muss in Mandatsnummer, Firma, Vorname, Nachname, Postleitzahl oder Ort vorkommen (FR-002).
         *     Höchstens 300 Abrufe je 10 Minuten und Konto; auch abgewiesene Eingaben zählen (FR-018). Der
         *     Lesezugriff ist vor der Antwort protokolliert, ohne Begriff (FR-016). {} liefert die
         *     Voreinstellung.
         */
        post: operations["listMandates"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/transfers": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Eigene Übergaben, offene zuerst, dann neueste (049 FR-008, FR-012)
         * @description Höchstens 200. Nennt Mandatsnummern, nie Namen oder andere Inhalte der Mandate. Der Lesezugriff ist
         *     vor der Antwort protokolliert (049 FR-020).
         */
        get: operations["listTransfers"];
        put?: never;
        /**
         * Eigene Mandate einer anderen Vertrauensperson anbieten (049 FR-001 bis FR-006)
         * @description Ändert keine Zuständigkeit; das tut erst acceptTransfer. Verlangt eine Anmeldung mit beiden Faktoren, die
         *     höchstens 5 Minuten zurückliegt.
         */
        post: operations["offerTransfer"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/transfers/count": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Zahl der Angebote, die auf die eigene Entscheidung warten (049 FR-008)
         * @description Nennt kein Mandat und wird nicht als Lesezugriff protokolliert.
         */
        get: operations["countTransfers"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/transfers/candidates": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Eigene Mandate und mögliche neue Vertrauenspersonen (049 FR-001, FR-002, FR-004)
         * @description Alle eigenen Mandate nach Nummer, auch gekündigte und archivierte. Der Lesezugriff ist vor der Antwort
         *     protokolliert.
         */
        get: operations["listTransferCandidates"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/transfers/{transferId}/acceptance": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID einer Übergabe von Mandaten (049) */
                transferId: components["parameters"]["TransferId"];
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Angebot annehmen, nur die neue Vertrauensperson (049 FR-007, FR-009, FR-010)
         * @description Übergibt alle Mandate, die noch übergehen können, zusammen oder keines; die übrigen stehen in keptBack.
         */
        post: operations["acceptTransfer"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/transfers/{transferId}/refusal": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID einer Übergabe von Mandaten (049) */
                transferId: components["parameters"]["TransferId"];
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Angebot ablehnen, nur die neue Vertrauensperson (049 FR-011) */
        post: operations["refuseTransfer"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/transfers/{transferId}/withdrawal": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID einer Übergabe von Mandaten (049) */
                transferId: components["parameters"]["TransferId"];
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Angebot zurückziehen, nur die bisherige Vertrauensperson (049 FR-011) */
        post: operations["withdrawTransfer"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/queries": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Eigene Mandate mit offener Rückfrage der Geschäftsstelle, älteste zuerst (046 FR-021)
         * @description Nur Rolle TRUSTED_PERSON. Der Lesezugriff ist vor der Antwort protokolliert (046 FR-016).
         */
        get: operations["listOpenQueries"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/reviews": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Eigene Mandate, deren Versicherungssummen zu überprüfen sind (040 FR-004)
         * @description Ändert nichts und berechnet die Fälligkeit bei jedem Abruf (040 FR-001). Am längsten nicht
         *     überprüfte zuerst, Seiten zu 50. Zählt zu den 300 Abrufen der Mandatsliste je 10 Minuten; der
         *     Lesezugriff ist vor der Antwort protokolliert (040 FR-012, FR-013).
         */
        get: operations["listDueReviews"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/reviews/count": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Zahl der eigenen Mandate, deren Versicherungssummen zu überprüfen sind (040 FR-005)
         * @description Nennt kein Mandat und wird nicht als Lesezugriff protokolliert; zählt zur selben Grenze wie listDueReviews.
         */
        get: operations["countDueReviews"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/position-search": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Sucht Versicherungspositionen in allen eigenen Mandaten oder in einem (026 FR-001)
         * @description Ändert nichts; POST nur, damit der Suchbegriff nicht in der Adresse steht (026 FR-016).
         *     Jedes Wort muss in einer Angabe vorkommen, mindestens eines in der Position selbst (FR-003).
         *     Höchstens 60 Suchen je 10 Minuten und Konto; auch abgewiesene Eingaben zählen (FR-017). Der
         *     Lesezugriff ist vor der Antwort protokolliert, ohne Suchbegriff (FR-015).
         */
        post: operations["searchPositions"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        get: operations["getMandate"];
        /** Alle erfassten Felder ersetzen */
        put: operations["updateMandate"];
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}/termination/preview": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        post: operations["previewTermination"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}/versions": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        /** @description Abgeschlossene Versionen des Versicherungsscheins mit Zusammenfassung, älteste zuerst (020 US3, US5); Lesezugriff wird protokolliert (FR-022) */
        get: operations["listVersions"];
        put?: never;
        /** @description „Versicherungsschein aktualisieren“: neue Version aus der letzten geltenden (020 FR-002). 409 VERSION_ALREADY_OPEN, ZEROED, solange das Mandat auf 0,00 € gesetzt ist (045 FR-007), ARCHIVED, STALE_VERSION */
        post: operations["openVersion"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}/versions/open/close": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** @description Schließt die offene Version ab (020 FR-005, FR-006): Schnappschuss mit allen Stammdaten, Zusammenfassung, Art, Gesamtsummen; danach unveränderlich */
        post: operations["closeVersion"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}/versions/open/discard": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** @description Verwirft die offene Version ab Version 2 (020 FR-017): Versicherungsschein wie in der letzten abgeschlossenen Version, Stammdaten bleiben; ein Wechsel des Versicherungsnehmers wird mit verworfen, alle Angaben des bisherigen gelten wieder (042 FR-006). 409 TERMINATED, solange die Kündigung des Erwerbers auf diesem Wechsel beruht (042 FR-016) */
        post: operations["discardVersion"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}/versions/open/contribution-floors": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        /** @description Stand am Stichtag für Reduzierungen je Wirtschaftsjahr, in das „gültig ab“ der offenen Version fallen kann (027 FR-013 bis FR-015), für den Hinweis im Abschlussdialog. Weder Prämiensatz noch Beitrag. Wird wie das Lesen des Mandats protokolliert. */
        get: operations["getContributionFloors"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}/versions/open/reset": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** @description Setzt eine Position, Gruppe, einen Raum oder ein Gebäude auf den Stand zu Beginn der Version zurück (020 FR-010, #55) */
        post: operations["resetVersionItem"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}/versions/{number}": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
                number: number;
            };
            cookie?: never;
        };
        /** @description Stand einer abgeschlossenen Version mit den Stammdaten zum Abschluss (020 FR-004, FR-012); Lesezugriff wird protokolliert */
        get: operations["getVersion"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}/versions/{number}/document": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
                number: number;
            };
            cookie?: never;
        };
        /** @description Beim Abschluss gespeichertes PDF der Version (021 FR-002, FR-013 bis FR-015, FR-019): Anhang Versicherungsschein-<Mandatsnummer>-V<Nummer>.pdf, Cache-Control no-store; Lesezugriff wird protokolliert. Stimmt die Prüfsumme nicht, 409 DOCUMENT_DAMAGED und Sicherheitsereignis DOCUMENT_INTEGRITY_FAILED. */
        get: operations["getVersionDocument"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}/versions/{number}/output": {
        parameters: {
            query: {
                kind: components["schemas"]["OutputKind"];
                /** @description Kennung eines Profils aus getOutputProfiles */
                profile: string;
            };
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
                number: number;
            };
            cookie?: never;
        };
        /** @description Zusammenstellung des beim Abschluss gespeicherten PDFs nach einem eigenen Profil (036 FR-010 bis FR-013, FR-031): Anhang Versicherungsschein-<Mandatsnummer>-V<Nummer>.pdf, Cache-Control no-store, nicht gespeichert; Rechte, Prüfsumme und Lesezugriff wie getVersionDocument. 409 PROFILE_NOT_AVAILABLE ohne Lesezugriff, wenn es das Profil in dieser Liste nicht gibt. Anlagen entstehen je Abruf aus der beim Abschluss gültigen Fassung (041 FR-020), das SEPA-Lastschriftmandat vom heutigen Stand und nur bei Einzugsermächtigung (041 FR-021, FR-022). 409 ANNEX_TEXT_MISSING, CREDITOR_MISSING oder NO_DIRECT_DEBIT, wenn deshalb nichts entsteht. */
        get: operations["getVersionOutput"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}/versions/{number}/output/{document}": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
                number: number;
                document: components["schemas"]["OutputDocument"];
            };
            cookie?: never;
        };
        /** @description Ein einzelnes Dokument zu einer abgeschlossenen Version, einmal und ohne Leerseiten (041 FR-023, FR-025): Anhang <Anlage>-<Mandatsnummer>-V<Nummer>.pdf, bei CERTIFICATE und CONTENTS Versicherungsschein-<Mandatsnummer>-V<Nummer>.pdf; sonst wie getVersionOutput. */
        get: operations["getVersionOutputDocument"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}/history": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        /** @description Historie je Position, Gruppe, Raum und Gebäude über alle abgeschlossenen Versionen (020 FR-008) außer aufgehobenen (045 FR-014), abgeleitet aus den Zusammenfassungen */
        get: operations["getVersionHistory"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}/termination": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** @description Kündigung oder Ausschluss erfassen (FR-027, FR-065, FR-069). 409 ARCHIVED, STALE_VERSION, ALREADY_TERMINATED (auch für einen Ausschluss, solange eine Kündigung des Erwerbers gilt, 042 FR-016), WOULD_ARCHIVE (das Mandat würde sofort archiviert, ohne dass davor gewarnt wurde; nichts geändert). */
        post: operations["terminateMandate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}/termination/error": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** @description Kündigung irrtümlich erfasst (030 FR-006, FR-007): entfernt die geltende Kündigung und ihr Schreiben. 409 ARCHIVED, STALE_VERSION, NOT_TERMINATED. */
        post: operations["removeErroneousTermination"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}/termination/revocation": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** @description Rücknahme mit dem Tag, an dem das Rücknahmeschreiben eingegangen ist (030 FR-001, FR-002). 422 receivedOn REQUIRED, FORMAT, DATE_RANGE (in der Zukunft) oder BEFORE_TERMINATION; 409 ARCHIVED, STALE_VERSION, NOT_TERMINATED. */
        post: operations["revokeTermination"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}/termination/revocation/error": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** @description Rücknahme irrtümlich erfasst (030 FR-008): die letzte Kündigung gilt wieder, das Rücknahmeschreiben wird gelöscht. 409 ARCHIVED, STALE_VERSION, NOT_REVOKED, WOULD_ARCHIVE (das Mandat würde inzwischen sofort archiviert, die Anfrage nennt das nicht). */
        post: operations["undoErroneousRevocation"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}/terminations/{number}/letters/{kind}": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
                /** @description Laufende Nummer der Kündigung im Mandat ab 1, siehe Termination und PastTermination */
                number: number;
                /** @description Kündigungs- oder Rücknahmeschreiben */
                kind: "termination" | "revocation";
            };
            cookie?: never;
        };
        /**
         * Schreiben herunterladen (030 FR-015, FR-021, FR-022)
         * @description Immer als Anhang (Kuendigung- oder Ruecknahme-<Mandatsnummer>-<Eingang>), mit dem beim Prüfen erkannten Format und Cache-Control no-store. Der Lesezugriff wird vorher protokolliert.
         */
        get: operations["getLetter"];
        /**
         * Schreiben ablegen oder ersetzen (030 FR-010 bis FR-014)
         * @description PDF mit höchstens 20 Seiten (unverändert gespeichert) oder JPEG/PNG bis 40 Megapixel (neu geschrieben als JPEG ohne Metadaten), höchstens 10 MB. Am archivierten Mandat nur ein fehlendes Schreiben, bis 31.12. X+3 und mit confirmed=true. 409 ARCHIVED, STALE_VERSION, LETTER_NOT_POSSIBLE; 422 letter SIZE, FORMAT, UNREADABLE, DIMENSIONS, PAGES, PASSWORD, ACTIVE_CONTENT oder confirmed REQUIRED.
         */
        put: operations["storeLetter"];
        post?: never;
        /**
         * Schreiben entfernen (030 FR-013, FR-014)
         * @description Am archivierten Mandat nur ein nachgereichtes Schreiben bis 24 Stunden nach dem Ablegen, sonst 409 ARCHIVED.
         */
        delete: operations["deleteLetter"];
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}/documents": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        /**
         * Unterschriebene Dokumente eines Mandats, neueste zuerst (044 FR-010)
         * @description Mit den abgeschlossenen Versionen für die Zuordnung. Der Lesezugriff wird vorher protokolliert.
         */
        get: operations["listSignedDocuments"];
        put?: never;
        /**
         * Unterschriebenes Dokument ablegen (044 FR-001 bis FR-008, FR-021)
         * @description PDF mit höchstens 20 Seiten (unverändert gespeichert) oder JPEG/PNG bis 40 Megapixel (neu geschrieben als JPEG ohne Metadaten), höchstens 10 MB. Dateiname und angegebener Typ werden nicht ausgewertet. Das Mandat und seine Version bleiben unverändert. Am archivierten Mandat bis 31.12. X+3 und mit confirmed true. 409 ARCHIVED, DOCUMENT_LIMIT (200 Dokumente oder zusammen 200 MB je Mandat); 422 file SIZE, FORMAT, UNREADABLE, DIMENSIONS, PAGES, PASSWORD, ACTIVE_CONTENT; versionNumber REQUIRED, UNKNOWN; label REQUIRED, LENGTH, INVALID_CHARACTERS, NOT_ALLOWED; confirmed REQUIRED.
         */
        post: operations["storeSignedDocument"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}/documents/{documentId}": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
                /** @description Kennung aus SignedDocument */
                documentId: string;
            };
            cookie?: never;
        };
        /**
         * Unterschriebenes Dokument herunterladen (044 FR-011, FR-032, FR-033)
         * @description Immer als Anhang (<Art>-<Mandatsnummer>[-V<Version>]), mit dem beim Prüfen erkannten Format und Cache-Control no-store. Der Lesezugriff wird vorher protokolliert.
         */
        get: operations["getSignedDocument"];
        put?: never;
        post?: never;
        /**
         * Unterschriebenes Dokument entfernen (044 FR-020, FR-021)
         * @description Am archivierten Mandat nur ein dort abgelegtes Dokument bis 24 Stunden nach dem Ablegen, sonst 409 ARCHIVED. Das Mandat und seine Version bleiben unverändert.
         */
        delete: operations["deleteSignedDocument"];
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}/direct-debit/revocation": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** @description Widerruf der Einzugsermächtigung eines archivierten Mandats (027 FR-024), neben dem Nachreichen eines Schreibens (030 FR-014) und der Berichtigung der Aushändigung (039 FR-009) die einzige Änderung an einem archivierten Mandat; das Mandat ist danach Barzahler. Mit versionNumber betrifft der Widerruf den bisherigen Versicherungsnehmer eines Wechsels, auch am aktiven Mandat, weil er für frühere Jahre, bis zum Abschluss des Wechsels und nach einer Kündigung des Erwerbers weiter zahlt (042 FR-014). 409 NOT_ARCHIVED (ohne versionNumber; aktive Mandate über updateMandate), NO_DIRECT_DEBIT, STALE_VERSION, ARCHIVED nach Löschung von Angaben gemäß 004 */
        post: operations["revokeDirectDebit"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}/handover/correction": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        /** @description Angaben für den Dialog „Aushändigung berichtigen“ (039 FR-004); ändert nichts. 409 HANDOVER_NOT_CORRECTABLE, wenn kein Datum gespeichert oder die Version nicht abgeschlossen ist (039 FR-010) */
        get: operations["getHandoverCorrection"];
        put?: never;
        /** @description Berichtigt das Datum der Aushändigung (039, Art. 16 DSGVO), auch bei gekündigten und archivierten Mandaten; altes und neues Datum und die Begründung stehen im Änderungsprotokoll. 409 HANDOVER_NOT_CORRECTABLE, STALE_VERSION; 422 documentsHandedOverOn mit REQUIRED, FORMAT, DATE_RANGE oder NOT_CHANGED, reason mit REQUIRED, LENGTH oder INVALID_CHARACTERS */
        post: operations["correctHandover"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}/queries": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        /** Rückfragen der Geschäftsstelle zu einem eigenen Mandat, neueste zuerst (046 FR-021) */
        get: operations["listMandateQueries"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}/queries/{queryId}/answer": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
                queryId: components["schemas"]["RandomId"];
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Offene Rückfrage beantworten; danach unveränderlich (046 FR-022)
         * @description Setzt die Meldung der Geschäftsstelle in derselben Änderung wieder auf „neu“.
         */
        post: operations["answerMandateQuery"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}/review": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        /** Ob und warum die Versicherungssummen eines eigenen Mandats zu überprüfen sind (040 FR-006) */
        get: operations["getSumReview"];
        put?: never;
        /**
         * Überprüfung ohne Änderung der Summen festhalten (040 FR-007)
         * @description Die Frist beginnt am heutigen Tag neu; Tag und Vermerk stehen im Änderungsprotokoll. 409 ARCHIVED,
         *     STALE_VERSION, VERSION_OPEN (Version in Bearbeitung) oder REVIEW_NOT_DUE (nicht fällig oder
         *     gekündigt); 422 note mit REQUIRED, LENGTH oder INVALID_CHARACTERS.
         */
        post: operations["confirmSumReview"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}/zero-version": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        /** @description Grenzen für „gültig ab“ und Stand an den Stichtagen, bevor ein gekündigtes Mandat auf 0,00 € gesetzt wird (045 FR-002, FR-005). Ändert nichts; wird wie das Lesen des Mandats protokolliert. 409 wie bei setMandateToZero, ohne STALE_VERSION */
        get: operations["getZeroVersionOptions"];
        put?: never;
        /** @description Setzt ein gekündigtes Mandat auf 0,00 € (045 FR-001 bis FR-008): schließt in einem Schritt eine Version der Art DECREASE ohne Positionen mit ihrem Dokument ab. 409 ARCHIVED, STALE_VERSION, NOT_TERMINATED, ZEROED (schon auf 0,00 € gesetzt), CONTRACT_ENDED (sofort wirksame Kündigung oder kein möglicher Tag mehr), VERSION_ALREADY_OPEN, NOTHING_INSURED (Gesamtsumme ist schon 0,00 €), SETTINGS_INCOMPLETE, TRUSTED_PERSON_INCOMPLETE oder DOCUMENT_FAILED wie bei closeVersion; 422 validFrom mit REQUIRED, FORMAT oder DATE_RANGE */
        post: operations["setMandateToZero"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}/policyholder-change": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        get?: never;
        /** @description Erfasst oder ersetzt den Wechsel des Versicherungsnehmers in der offenen Version ab Version 2; ohne offene Version öffnet das Speichern die nächste (042 FR-001 bis FR-006). Bis zum Abschluss gilt der bisherige für Einzug und Export. 409 FIRST_VERSION (Version 1 nicht abgeschlossen), POLICYHOLDER_EDITED (in der offenen Version steht schon ein anderer Name), TERMINATED (der Erwerber hat gekündigt, FR-016), ZEROED (ohne offene Version, solange das Mandat auf 0,00 € gesetzt ist, 045 FR-007), ARCHIVED, STALE_VERSION; 422 reason mit REQUIRED; effectiveOn mit REQUIRED, FORMAT oder DATE_RANGE; knownOn mit FORMAT, DATE_RANGE oder NOT_ALLOWED; Angaben zur Person wie bei updateMandate */
        put: operations["changePolicyholder"];
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}/policyholder-change/withdrawal": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** @description Nimmt den Wechsel der offenen Version zurück: Name, Anschrift, Kontakt, Einzugsermächtigung und Bankverbindung des bisherigen gelten wieder; die Version bleibt offen (042 FR-006). 409 NO_POLICYHOLDER_CHANGE, TERMINATED (FR-016), ARCHIVED, STALE_VERSION */
        post: operations["withdrawPolicyholderChange"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}/deletion": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Fehlanlage löschen (FR-066, FR-067) */
        post: operations["deleteErroneousMandate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}/objection": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Widerspruch erfassen; das Mandat wird gelöscht (FR-067, FR-068) */
        post: operations["recordObjection"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}/positions": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Position anlegen; die zugehörige Versicherungssumme wird aus den Positionen berechnet (010 FR-005) */
        post: operations["createPosition"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}/positions/{positionId}": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
                positionId: components["parameters"]["PositionId"];
            };
            cookie?: never;
        };
        get?: never;
        /** Position ändern; ein Wechsel der Art, der Angaben entfernt, braucht die Bestätigung (010 FR-012) */
        put: operations["updatePosition"];
        post?: never;
        /** Position und ihr Foto entfernen; ohne Positionen ist die Summe wieder frei erfassbar */
        delete: operations["deletePosition"];
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}/buildings": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Gebäude unter 4. Häusliches Inventar anlegen (016 FR-006); kommt ans Ende der Gebäude und bekommt seine zwei Standardgruppen. Höchstens 20 je Mandat (422 TOO_MANY an buildings), Bezeichnung im Mandat eindeutig ohne Groß-/Kleinschreibung (422 DUPLICATE an name) */
        post: operations["createBuilding"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}/buildings/{buildingId}": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
                buildingId: components["schemas"]["RandomId"];
            };
            cookie?: never;
        };
        get?: never;
        /** Bezeichnung eines Gebäudes ändern (016 FR-006) */
        put: operations["updateBuilding"];
        post?: never;
        /** Gebäude mit seinen Räumen, Standardgruppen, Positionen und deren Fotos entfernen (016 FR-009). Das letzte Gebäude bleibt (422 LAST_BUILDING an buildings). Hat es Positionen, ist confirmContentsDeleted=true nötig, sonst 422 CONFIRMATION_REQUIRED an building */
        delete: operations["deleteBuilding"];
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}/household-order": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        get?: never;
        /** Reihenfolge der Gebäude und je Gebäude seiner Räume setzen (016 FR-006a, FR-006b; Drag & Drop). Jedes Gebäude und jeder Raum unter householdContents genau einmal, keine Standardgruppe (422 NOT_A_PERMUTATION an buildings bzw. rooms); ein Raum unter einem anderen Gebäude wechselt dorthin mit seinen Positionen */
        put: operations["reorderHousehold"];
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}/position-groups": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Gruppe (Raum, Stall oder freie Gruppe) unter einer Summe mit Positionen anlegen (015 FR-001, FR-002); höchstens 50 je Mandat ohne Standardgruppen (422 TOO_MANY an groups), Bezeichnung je Summe eindeutig ohne Groß-/Kleinschreibung (422 DUPLICATE an name); unter householdContents dürfen Räume gleich heißen (die Oberfläche weist auf den Namenskonflikt hin), nur nicht wie eine Standardgruppe des Gebäudes (422 DUPLICATE an name; 016 FR-007); ein neuer Raum kommt ans Ende der Räume seines Gebäudes (016 FR-006b) */
        post: operations["createPositionGroup"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}/position-groups/{groupId}": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
                groupId: components["schemas"]["RandomId"];
            };
            cookie?: never;
        };
        get?: never;
        /** Art, Bezeichnung, Sortierreihenfolge oder Gebäude einer Gruppe ändern; die Summe bleibt (422 IMMUTABLE an insuredSum). Ein Raum mit anderem Gebäude wechselt mit seinen Positionen ans Ende der Räume dort (016 FR-008). Standardgruppen lassen sich nicht ändern (422 STANDARD_GROUP an group) */
        put: operations["updatePositionGroup"];
        post?: never;
        /** Gruppe mit ihren Positionen und deren Fotos entfernen (015 FR-007). Hat sie Positionen, ist confirmPositionsDeleted=true nötig, sonst 422 CONFIRMATION_REQUIRED an group. Standardgruppen lassen sich nicht löschen (422 STANDARD_GROUP an group) */
        delete: operations["deletePositionGroup"];
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}/positions/{positionId}/template": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
                positionId: components["parameters"]["PositionId"];
            };
            cookie?: never;
        };
        /**
         * Vorlage und offener Vorschlag einer Position (048 FR-003, FR-019)
         * @description templateId ist die Herkunft (037) oder die Zuordnung (048); beides ändert das Mandat nicht.
         */
        get: operations["getPositionTemplateState"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/mandates/{mandateId}/positions/{positionId}/photo": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
                positionId: components["parameters"]["PositionId"];
            };
            cookie?: never;
        };
        /** Foto als JPEG ohne Metadaten (010 FR-021) */
        get: operations["getPositionPhoto"];
        /** Foto hochladen oder ersetzen; JPEG oder PNG bis 10 MB und 40 Megapixel, gespeichert neu geschrieben als JPEG ohne Metadaten (010 FR-020, FR-022) */
        put: operations["uploadPositionPhoto"];
        post?: never;
        delete: operations["deletePositionPhoto"];
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/organisation": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Öffentliche Angaben der Organisation, ohne Anmeldung (006 FR-008, FR-009)
         * @description Antwortet mit Cache-Control no-cache, damit Änderungen beim nächsten Seitenaufruf gelten (FR-014).
         */
        get: operations["getOrganisation"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/organisation/logo": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Programm-Logo, ohne Anmeldung (022 FR-007, FR-011)
         * @description Nur als Bild einbinden (img). Antwort mit Content-Type des geprüften Typs,
         *     X-Content-Type-Options nosniff, Content-Disposition inline, Cache-Control no-cache, ETag
         *     (SHA-256) und der CSP der API (default-src 'none'; sandbox).
         */
        get: operations["getProgramLogo"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/organisation/vat-rates": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Umsatzsteuersätze für die Umrechnung bei „optierend“ (008 FR-005, FR-012)
         * @description Nur Rolle VERTRAUENSPERSON mit beiden Faktoren. Nur die Sätze, deren Zeitraum den heutigen
         *     Tag (Europe/Berlin) enthält, je Satzart einer. Ohne gespeicherte Sätze gelten die
         *     gesetzlichen (heute 19 % vorausgewählt und 7 %).
         */
        get: operations["getVatRates"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/organisation/faq": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Häufige Fragen für Vertrauenspersonen (038 FR-001, FR-002) */
        get: operations["getFaq"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/organisation/sum-limits": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Höchstanteil der Aufräumungs- und Rettungskosten (013 FR-005, FR-010)
         * @description Nur Rolle VERTRAUENSPERSON mit beiden Faktoren. Ohne Einstellung gilt 15 %.
         */
        get: operations["getSumLimits"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/organisation/single-item-rules": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Heute gültige Regeln für Einzelstücke über der Wertgrenze (019 FR-014)
         * @description Nur Rolle VERTRAUENSPERSON mit beiden Faktoren. Ohne Einstellung gilt die Voreinstellung 50000 / 50 / 10 / 50000.
         */
        get: operations["getSingleItemRules"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/reference-values": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Aktuelle Referenzerträge und -preise als Orientierung (014 FR-014, FR-020)
         * @description Nur Rolle VERTRAUENSPERSON mit beiden Faktoren. Werte werden nie in Mandate übernommen.
         */
        get: operations["getReferenceValues"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/position-proposals": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Eigene Vorschläge, neueste zuerst (048 FR-004)
         * @description Höchstens 200. Nennt nicht, wer entschieden hat.
         */
        get: operations["listOwnProposals"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/position-proposals/unseen-count": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Zahl der entschiedenen, noch nicht gesehenen eigenen Vorschläge (048 FR-011) */
        get: operations["countUnseenProposals"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/position-proposals/seen": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Entschiedene eigene Vorschläge als gesehen vermerken (048 FR-011) */
        post: operations["markProposalsSeen"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/position-proposals/{proposalId}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        post?: never;
        /**
         * Offenen eigenen Vorschlag zurückziehen (048 FR-004)
         * @description Der Vorschlag wird gelöscht; die Position bleibt. Fremde und unbekannte gleich: 404.
         */
        delete: operations["withdrawProposal"];
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/position-templates": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Alle Vorlagen für Positionen (037 FR-005, FR-010)
         * @description Nur Rolle TRUSTED_PERSON mit beiden Faktoren. Enthält auch zurückgezogene Vorlagen (active
         *     false), damit das Formular die Herkunft einer alten Position nennen kann; zur Auswahl stehen
         *     nur gültige. Reihenfolge: Summe, Gruppe, Titel.
         */
        get: operations["getPositionTemplates"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/bank-directory": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Ganzes Bankleitzahlenverzeichnis in Gebrauch (007 FR-006, FR-012)
         * @description Für die Ermittlung der Bank im Browser; die IBAN oder Bankleitzahl wird nie an den Server
         *     gesendet. Nur Rolle VERTRAUENSPERSON mit beiden Faktoren. ETag = SHA-256 der Fassung in
         *     Gebrauch, Cache-Control "private, no-cache"; mit Accept-Encoding gzip komprimiert.
         */
        get: operations["getBankDirectory"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/bank-directory/notices": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Offene Hinweise zum Bankleitzahlenverzeichnis für den Administrator (007 FR-017, R-20)
         * @description Hinweise, die dieser Administrator noch nicht bestätigt hat, neueste zuerst, höchstens 10.
         *     Ohne Abruf von der Bundesbank (VERA_BANK_DIRECTORY_DOWNLOAD=false) immer leer.
         */
        get: operations["getBankDirectoryNotices"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/bank-directory/notices/review": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Hinweise zum Bankleitzahlenverzeichnis bis einschließlich eines Hinweises bestätigen (R-20) */
        post: operations["reviewBankDirectoryNotices"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/organisation": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Organisation mit Version und letzter Änderung (006 US3) */
        get: operations["getAdminOrganisation"];
        /**
         * Angaben ändern (erneute Anmeldung ≤ 5 min; 006 FR-011 bis FR-014)
         * @description Ohne Unterschied zum gespeicherten Stand bleibt alles unverändert, ohne Verlauf und Ereignis.
         */
        put: operations["changeOrganisation"];
        /** Organisation anlegen (erneute Anmeldung ≤ 5 min; 006 FR-001 bis FR-007, FR-011, FR-013) */
        post: operations["createOrganisation"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/organisation/history": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Änderungsverlauf mit alten und neuen Werten, neueste zuerst (006 FR-013) */
        get: operations["getOrganisationHistory"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/organisation/vat-rates": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Satzarten mit allen Zeiträumen, Version und letzter Änderung (008 FR-012) */
        get: operations["getAdminVatRates"];
        /**
         * Umsatzsteuersätze ersetzen (erneute Anmeldung ≤ 5 min; 008 FR-012, FR-013)
         * @description Ohne Unterschied bleibt alles unverändert. Sonst Verlaufseintrag (Feld VAT_RATES, alte und
         *     neue Sätze als Text) und Sicherheitsereignis ORGANISATION_CHANGED mit kind VAT_RATES.
         *     Fehlercodes je Feld: kinds REQUIRED, TOO_MANY, ONE_PRESELECTED_REQUIRED;
         *     kinds[i].label REQUIRED, TOO_SHORT, TOO_LONG, INVALID_CHARACTERS, INVALID_SPACES, DUPLICATE;
         *     kinds[i].note TOO_SHORT, TOO_LONG, INVALID_CHARACTERS, INVALID_SPACES;
         *     kinds[i].preselected REQUIRED; kinds[i].periods REQUIRED, TOO_MANY;
         *     kinds[i].periods[j].rate REQUIRED, INVALID_FORMAT, OUT_OF_RANGE;
         *     kinds[i].periods[j].validFrom REQUIRED, INVALID_FORMAT, OUT_OF_RANGE, OVERLAP (Zeitraum
         *     überschneidet sich mit einem früher beginnenden derselben Satzart; ein offenes Ende gilt
         *     für immer); kinds[i].periods[j].validUntil INVALID_FORMAT, OUT_OF_RANGE, BEFORE_VALID_FROM.
         */
        put: operations["changeVatRates"];
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/organisation/sum-limits": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Höchstanteil der Aufräumungskosten mit Version und letzter Änderung (013 FR-010) */
        get: operations["getAdminSumLimits"];
        /**
         * Höchstanteil der Aufräumungskosten ändern (erneute Anmeldung ≤ 5 min; 013 FR-010, FR-011)
         * @description Ohne Unterschied bleibt alles unverändert. Sonst Verlaufseintrag je geändertem Wert (Feld
         *     CLEARANCE_LIMIT bzw. HARVEST_CLEARANCE_RANGE, alter und neuer Wert) und Sicherheitsereignis
         *     ORGANISATION_CHANGED. Fehlercodes: clearanceMaxPercent REQUIRED, INVALID_FORMAT, OUT_OF_RANGE (1 bis 50);
         *     harvestClearanceMinPercent/harvestClearanceMaxPercent REQUIRED, INVALID_FORMAT, OUT_OF_RANGE (0 bis 100;
         *     Untergrenze nicht kleiner als Obergrenze: OUT_OF_RANGE an harvestClearanceMinPercent; 014 FR-012).
         */
        put: operations["changeSumLimits"];
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/organisation/letterhead": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Briefkopf und feste Texte des Versicherungsscheins mit Version (021 FR-011, FR-018) */
        get: operations["getAdminLetterhead"];
        /**
         * Briefkopf und feste Texte ändern (erneute Anmeldung ≤ 5 min; 021 FR-011)
         * @description Ohne Unterschied bleibt alles unverändert. Sonst Verlaufseintrag (Feld LETTERHEAD bzw.
         *     DOCUMENT_TEXTS) und Sicherheitsereignis ORGANISATION_CHANGED, beide ohne Werte. Gilt für
         *     Versionen, die danach abgeschlossen werden. Fehlercodes je Feld: REQUIRED (Texte),
         *     TOO_LONG, INVALID_CHARACTERS; bankIban wie 007 (INVALID_IBAN). Passen Kopf oder Fuß des
         *     Versicherungsscheins mit diesem Briefkopf nicht auf die Seite, TOO_LONG_FOR_DOCUMENT an
         *     documentHeader bzw. documentFooter (021 FR-020); nichts wird gekürzt. Ist der Briefkopf danach
         *     vollständig, entstehen fehlende Dokumente früherer Versionen im Hintergrund (FR-015a).
         */
        put: operations["changeLetterhead"];
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/organisation/letterhead/sample": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Probedokument mit erfundenen Daten und dem eingegebenen Briefkopf (021 FR-020, 022 FR-004)
         * @description Speichert nichts. Fehlercodes wie bei changeLetterhead, auch TOO_LONG_FOR_DOCUMENT; version
         *     wird nur auf Vorhandensein geprüft. Mit certificateLogo zeigt es diese Datei, geprüft wie
         *     checkLogo (Feldfehler an certificateLogo, zählt zur Nutzungsgrenze); ohne das gespeicherte
         *     Logo. Anfragen bis 3 MB.
         */
        post: operations["sampleLetterheadDocument"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/organisation/logos": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Beide Logos und die Höchstgröße mit Versionen (022 FR-001, FR-008) */
        get: operations["getAdminLogos"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/organisation/logos/{usage}": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description Verwendung des Logos (022) */
                usage: components["parameters"]["LogoUsage"];
            };
            cookie?: never;
        };
        /** Gespeichertes Logo als Bild, nur für Administratoren (022 FR-001) */
        get: operations["getAdminLogoImage"];
        /**
         * Logo prüfen und speichern (erneute Anmeldung ≤ 5 min; 022 FR-001 bis FR-006)
         * @description Prüft wie checkLogo, beim Versicherungsschein auch die Passung in den Kopf. Verlaufseintrag
         *     PROGRAM_LOGO bzw. CERTIFICATE_LOGO (Typ, Größe, Prüfsumme) und Sicherheitsereignis
         *     ORGANISATION_CHANGED ohne Werte. Zählt zur Nutzungsgrenze (FR-012).
         */
        put: operations["saveLogo"];
        post?: never;
        /** Logo entfernen; das Bild wird gelöscht (erneute Anmeldung ≤ 5 min; 022 FR-001) */
        delete: operations["removeLogo"];
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/organisation/logos/{usage}/check": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description Verwendung des Logos (022) */
                usage: components["parameters"]["LogoUsage"];
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Ausgewählte Datei prüfen, nichts speichern (022 FR-001 bis FR-006)
         * @description Erkennung am Inhalt; Feldfehler an logo: TOO_LARGE (über der Höchstgröße),
         *     UNSUPPORTED_TYPE, FORBIDDEN_CONTENT, TEXT_NOT_ALLOWED, UNREADABLE, TOO_LONG_FOR_DOCUMENT
         *     (nur certificate). Zählt zur Nutzungsgrenze (FR-012).
         */
        post: operations["checkLogo"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/organisation/logo-settings": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        /**
         * Höchstgröße für Logos ändern (erneute Anmeldung ≤ 5 min; 022 FR-008)
         * @description 100000 bis 2000000 in Schritten von 100000 (OUT_OF_RANGE an maxBytes). Verlaufseintrag
         *     LOGO_MAX_BYTES und Sicherheitsereignis ORGANISATION_CHANGED.
         */
        put: operations["changeLogoSettings"];
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/organisation/legacy-import": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Schalter der Übernahme aus dem Altsystem (024 FR-001)
         * @description Vom Schlüssel nur, ob er konfiguriert ist; nie der Schlüssel selbst.
         */
        get: operations["getLegacyImportSetting"];
        /**
         * Übernahme ein- oder ausschalten (erneute Anmeldung ≤ 5 min; 024 FR-001)
         * @description Verlaufseintrag LEGACY_IMPORT (an/aus) und Sicherheitsereignis ORGANISATION_CHANGED mit kind
         *     LEGACY_IMPORT. Einschalten ohne konfigurierten Schlüssel: 409 KEY_MISSING.
         */
        put: operations["changeLegacyImportSetting"];
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/organisation/handover-rules": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Zeitraum der Aushändigung mit allen Einträgen, Version und letzter Änderung (033 FR-010) */
        get: operations["getAdminHandoverRules"];
        /**
         * Zeitraum der Aushändigung ändern (erneute Anmeldung ≤ 5 min; 033 FR-010)
         * @description Ohne Unterschied bleibt alles unverändert. Sonst Verlaufseintrag (Feld HANDOVER_RULES, alter
         *     und neuer Stand) und Sicherheitsereignis ORGANISATION_CHANGED. Fehlercodes: periods REQUIRED,
         *     TOO_MANY; an periods[i].validFrom REQUIRED, INVALID_FORMAT, INVALID_DATE, FIRST_FROM (frühester
         *     Eintrag nicht ab 1900-01-01), OVERLAP (Tag doppelt); an periods[i].days REQUIRED, OUT_OF_RANGE
         *     (1 bis 365); version REQUIRED, OUT_OF_RANGE.
         */
        put: operations["changeHandoverRules"];
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/organisation/review-rules": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Regel für die Überprüfung der Versicherungssummen mit allen Einträgen, Version und letzter Änderung (040 FR-010) */
        get: operations["getAdminSumReviewRules"];
        /**
         * Regel für die Überprüfung der Versicherungssummen ändern (erneute Anmeldung ≤ 5 min; 040 FR-010)
         * @description Ohne Unterschied bleibt alles unverändert. Sonst Verlaufseintrag (Feld REVIEW_RULES, alter und
         *     neuer Stand) und Sicherheitsereignis ORGANISATION_CHANGED. Fehlercodes: periods REQUIRED,
         *     TOO_MANY; an periods[i].validFrom REQUIRED, INVALID_FORMAT, INVALID_DATE, FIRST_FROM (frühester
         *     Eintrag nicht ab 1900-01-01), OVERLAP (Tag doppelt); an periods[i].years und
         *     periods[i].yearsAfterReview (je 1 bis 10) und periods[i].harvestDeviationPercent (5 bis 100) REQUIRED, OUT_OF_RANGE; version REQUIRED,
         *     OUT_OF_RANGE.
         */
        put: operations["changeSumReviewRules"];
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/organisation/acquirer-termination-rules": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Frist der Kündigung durch den Erwerber mit allen Einträgen, Version und letzter Änderung (042 FR-018) */
        get: operations["getAdminAcquirerTerminationRules"];
        /**
         * Frist der Kündigung durch den Erwerber ändern (erneute Anmeldung ≤ 5 min; 042 FR-018)
         * @description Ohne Unterschied bleibt alles unverändert. Sonst Verlaufseintrag (Feld ACQUIRER_TERMINATION_RULES, alter
         *     und neuer Stand) und Sicherheitsereignis ORGANISATION_CHANGED. Fehlercodes: periods REQUIRED,
         *     TOO_MANY; an periods[i].validFrom REQUIRED, INVALID_FORMAT, INVALID_DATE, FIRST_FROM (frühester
         *     Eintrag nicht ab 1900-01-01), OVERLAP (Tag doppelt); an periods[i].months REQUIRED, OUT_OF_RANGE
         *     (1 bis 12; kürzer verbietet § 98 VVG); version REQUIRED, OUT_OF_RANGE.
         */
        put: operations["changeAcquirerTerminationRules"];
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/organisation/faq": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Häufige Fragen mit Version und letzter Änderung (038 FR-005) */
        get: operations["getAdminFaq"];
        /**
         * Häufige Fragen ändern (erneute Anmeldung ≤ 5 min; 038 FR-005 bis FR-010)
         * @description Ersetzt die ganze Liste. Ohne Unterschied bleibt alles unverändert. Sonst Verlaufseintrag (Feld
         *     FAQ, betroffene Einträge alt und neu) und Sicherheitsereignis ORGANISATION_CHANGED ohne Text.
         *     Fehlercodes: entries REQUIRED, TOO_MANY (über 50), TOTAL_TOO_LONG (zusammen über 20.000
         *     Zeichen); entries[i] REQUIRED; an entries[i].topic, entries[i].question und entries[i].answer
         *     REQUIRED, TOO_SHORT, TOO_LONG, INVALID_CHARACTERS; entries[i].question DUPLICATE (im selben
         *     Thema schon vorhanden); version REQUIRED, OUT_OF_RANGE.
         */
        put: operations["changeFaq"];
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/organisation/licence": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Zulassungsnummer des Vereins als Versicherer (043 FR-020) */
        get: operations["getLicenceNumber"];
        /**
         * Zulassungsnummer ändern oder entfernen (erneute Anmeldung ≤ 5 min; 043 FR-020 bis FR-022)
         * @description Steht sofort im Kopf jedes ausgegebenen Informationsblatts. null oder leer entfernt sie. Ohne
         *     Unterschied bleibt alles unverändert. Sonst Verlaufseintrag (Feld LICENCE_NUMBER) und
         *     Sicherheitsereignis ORGANISATION_CHANGED ohne Nummer. Erlaubt sind Buchstaben, Ziffern,
         *     Leerzeichen und . - / ( ), beginnend mit Buchstabe oder Ziffer. Fehlercodes: number TOO_LONG
         *     (über 60 Zeichen), INVALID_CHARACTERS; version REQUIRED, OUT_OF_RANGE.
         */
        put: operations["changeLicenceNumber"];
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/annexes": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Texte der Anlagen zum Antrag mit allen Fassungen (041 FR-010, FR-011) */
        get: operations["getAnnexTexts"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/annexes/{kind}/versions": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                kind: components["schemas"]["AnnexKind"];
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Neue Fassung einer Anlage veröffentlichen (erneute Anmeldung ≤ 5 min; 041 FR-011 bis FR-013)
         * @description Gilt sofort; frühere Fassungen bleiben unverändert. Ohne Unterschied zur neuesten Fassung bleibt
         *     alles unverändert. Sonst Sicherheitsereignis ANNEX_TEXT_PUBLISHED ohne Text. version ist die
         *     Nummer der gelesenen Fassung, 0 ohne Fassung. Das Produktinformationsblatt verlangt sheet, jede
         *     andere Anlage text (043 FR-013). Fehlercodes: text REQUIRED, TOO_LONG (über 20.000 Zeichen),
         *     TOO_MANY_LINES (über 1.000), INVALID_CHARACTERS, NOT_ALLOWED; sheet REQUIRED, NOT_ALLOWED, TOO_LONG
         *     (zusammen über 20.000 Zeichen), TOO_MANY_PAGES (über drei Seiten); an jedem Feld von sheet, zum
         *     Beispiel sheet.insured, REQUIRED, TOO_LONG, TOO_MANY_LINES, INVALID_CHARACTERS, ITEM_REQUIRED (keine
         *     Zeile mit „- “, wo die Verordnung Zeichen verlangt); version REQUIRED, OUT_OF_RANGE. 429 ab der 51.
         *     Veröffentlichung am Tag.
         */
        post: operations["publishAnnexText"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/annexes/{kind}/versions/{number}": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                kind: components["schemas"]["AnnexKind"];
                number: number;
            };
            cookie?: never;
        };
        /** Eine Fassung einer Anlage (041 FR-011) */
        get: operations["getAnnexTextVersion"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/annexes/{kind}/sample": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                kind: components["schemas"]["AnnexKind"];
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Probedokument mit erfundenen Angaben und dem eingegebenen Text (041 FR-014)
         * @description Speichert nichts. Fehlercodes an text und sheet wie bei publishAnnexText, ohne TOO_MANY_PAGES.
         */
        post: operations["createAnnexSample"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/organisation/single-item-rules": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Alle Zeiträume der Regeln für Einzelstücke mit Version und letzter Änderung (019 FR-014) */
        get: operations["getAdminSingleItemRules"];
        /**
         * Regeln für Einzelstücke ändern (erneute Anmeldung ≤ 5 min; 019 FR-014, FR-015)
         * @description Ohne Unterschied bleibt alles unverändert. Sonst Verlaufseintrag (Feld SINGLE_ITEM_RULES,
         *     alter und neuer Stand) und Sicherheitsereignis ORGANISATION_CHANGED. Laufende Pläne behalten
         *     die Fassung zum Datum ihrer ersten Abschreibung (019 FR-011). Fehlercodes an
         *     periods[i].<feld>: REQUIRED, INVALID_FORMAT, INVALID_DATE, OUT_OF_RANGE (valueLimit und floor
         *     1 bis 999999999, outsideSharePercent 1 bis 99, depreciationPercent 0.1 bis 100),
         *     FLOOR_ABOVE_LIMIT (an floor), FIRST_FROM (erster Zeitraum nicht ab 1900-01-01, an validFrom),
         *     GAP bzw. OVERLAP (an validFrom), OPEN_END (letzter Zeitraum mit Ende oder früherer ohne Ende,
         *     an validUntil); periods mit TOO_MANY (über 50).
         */
        put: operations["changeSingleItemRules"];
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/reference-values": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Stand, letzte Abrufe und Verlauf der Referenzpreise (014 FR-016, FR-019, FR-021) */
        get: operations["getAdminReferenceValues"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/organisation/review": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Prüfung der Angaben nach der Änderung durch einen anderen Administrator bestätigen (Hinweis zu R-19) */
        post: operations["reviewOrganisation"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/absence-transfers": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Gesperrte Konten mit Mandaten und Übergaben dazu (049 FR-013, FR-016)
         * @description Offene Übergaben gesperrter Personen und alle nach Ausfall angebotenen, höchstens 200, offene zuerst. Der
         *     Lesezugriff ist vor der Antwort protokolliert.
         */
        get: operations["listAbsenceTransfers"];
        put?: never;
        /**
         * Mandate eines gesperrten Kontos anbieten (049 FR-013 bis FR-015)
         * @description Auch Mandate mit offener Version oder Entwurf. Die handelnde Person kann sich nicht selbst wählen. Verlangt eine
         *     Anmeldung mit beiden Faktoren, die höchstens 5 Minuten zurückliegt.
         */
        post: operations["offerAbsenceTransfer"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/absence-transfers/candidates": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Mandate eines gesperrten Kontos und mögliche neue Vertrauenspersonen (049 FR-014)
         * @description policyholderName ist nur für die Rolle OFFICE_MANAGER gefüllt. Der Lesezugriff ist vor der Antwort protokolliert.
         */
        get: operations["listAbsenceTransferCandidates"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/absence-transfers/{transferId}/withdrawal": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID einer Übergabe von Mandaten (049) */
                transferId: components["parameters"]["TransferId"];
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Angebot zurückziehen (049 FR-016)
         * @description Nach Ausfall angebotene und offene eigene Angebote eines gesperrten Kontos; andere ergeben 404.
         */
        post: operations["withdrawAbsenceTransfer"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/office/notices": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Meldungen der Geschäftsstelle (046 FR-009)
         * @description OPEN zeigt neue und gesehene, neueste zuerst; DONE erledigte, zuletzt erledigte zuerst. Seiten
         *     zu 50. Der Lesezugriff ist vor der Antwort mit den Mandaten der Seite protokolliert (046 FR-016).
         */
        get: operations["listOfficeNotices"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/office/notices/count": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Zahl der neuen Meldungen für das Menü (046 FR-015)
         * @description Nennt kein Mandat und wird nicht als Lesezugriff protokolliert; zählt zur selben Grenze wie listOfficeNotices.
         */
        get: operations["countOfficeNotices"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/office/notices/{noticeId}": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID einer Meldung an die Geschäftsstelle (046) */
                noticeId: components["parameters"]["NoticeId"];
            };
            cookie?: never;
        };
        /**
         * Eine Meldung mit Änderungen, Kündigung und Rückfragen (046 FR-010)
         * @description Öffnet ein OFFICE_MANAGER eine neue Meldung, ist sie danach gesehen (046 FR-012). Der Lesezugriff ist vor der Antwort protokolliert.
         */
        get: operations["getOfficeNotice"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/office/notices/{noticeId}/completion": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID einer Meldung an die Geschäftsstelle (046) */
                noticeId: components["parameters"]["NoticeId"];
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Gesehene Meldung erledigen, nur OFFICE_MANAGER (046 FR-012, FR-023)
         * @description Schließt eine offene Rückfrage ohne Antwort. Ist die Meldung schon erledigt, antwortet der gespeicherte Stand.
         */
        post: operations["completeOfficeNotice"];
        /**
         * Erledigte Meldung wieder öffnen, nur OFFICE_MANAGER (046 FR-012)
         * @description Ist die Meldung nicht erledigt, bleibt sie unverändert.
         */
        delete: operations["reopenOfficeNotice"];
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/office/notices/{noticeId}/queries": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID einer Meldung an die Geschäftsstelle (046) */
                noticeId: components["parameters"]["NoticeId"];
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Rückfrage an die zuständige Vertrauensperson, nur OFFICE_MANAGER (046 FR-020) */
        post: operations["askOfficeQuery"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/office/notices/{noticeId}/certificate": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID einer Meldung an die Geschäftsstelle (046) */
                noticeId: components["parameters"]["NoticeId"];
            };
            cookie?: never;
        };
        /**
         * Seite „Versicherungsschein“ der gemeldeten Version (046 FR-011)
         * @description Nur diese Seite des beim Abschluss gespeicherten PDF: Anhang Versicherungsschein-<Mandatsnummer>-V<Nummer>.pdf, Cache-Control no-store; der Lesezugriff ist vorher protokolliert. Stimmt die Prüfsumme nicht, 409 DOCUMENT_DAMAGED und Sicherheitsereignis DOCUMENT_INTEGRITY_FAILED.
         */
        get: operations["getOfficeCertificate"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/office/notices/{noticeId}/signed-certificates/{documentId}": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID einer Meldung an die Geschäftsstelle (046) */
                noticeId: components["parameters"]["NoticeId"];
                /** @description Kennung aus OfficeNoticeDetails.signedCertificates */
                documentId: string;
            };
            cookie?: never;
        };
        /**
         * Unterschriebener Versicherungsschein der gemeldeten Version (046 FR-026)
         * @description Die Datei, wie die Vertrauensperson sie abgelegt hat (044): Anhang Versicherungsschein-<Mandatsnummer>-V<Nummer>-unterschrieben, Cache-Control no-store; der Lesezugriff ist vorher protokolliert. Andere unterschriebene Dokumente und andere Versionen ergeben 404.
         */
        get: operations["getOfficeSignedCertificate"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/office/checks": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Prüfcode eines Versicherungsscheins prüfen, OFFICE_MANAGER und OFFICE_CLERK (047 FR-006)
         * @description Ändert nichts; POST, damit Prüfdaten nie in einer Adresse stehen. NOT_GENUINE hat immer denselben Rumpf, ob Mandat, Version oder Signatur falsch sind oder das Mandat gelöscht oder eingeschränkt ist. Protokolliert vor der Antwort. Nach 20 nicht passenden Codes in 10 Minuten 429.
         */
        post: operations["checkCertificate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/office/legacy-checks": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Prüfcode aus dem Altsystem prüfen, OFFICE_MANAGER und OFFICE_CLERK (047 FR-013)
         * @description Deckt nur Gesamtsumme und Anzahl der Positionen ab, nicht Mandatsnummer, Name und Datum. Ändert nichts; dieselben Grenzen wie checkCertificate.
         */
        post: operations["checkLegacyCertificate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/exports": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Eigene Exporte der letzten 24 Stunden mit Status (005) */
        get: operations["listExports"];
        put?: never;
        /**
         * Export anfordern (erneute Anmeldung ≤ 5 min; 005 FR-001, FR-007, FR-021, FR-024)
         * @description Antwortet sofort; die Datei entsteht im Hintergrund. Das Passwort steht nur in dieser Antwort
         *     und wird nie wieder ausgegeben.
         */
        post: operations["requestExport"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/exports/options": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Angebotene Arten des Exports (005 FR-025) */
        get: operations["getExportOptions"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/exports/trusted-persons": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Auswahl für den Umfang „Mandate einer Vertrauensperson“ (005 FR-007) */
        get: operations["listExportTrustedPersons"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/exports/{exportId}": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                exportId: components["parameters"]["ExportId"];
            };
            cookie?: never;
        };
        /** Status eines eigenen Exports */
        get: operations["getExport"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/exports/{exportId}/file": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                exportId: components["parameters"]["ExportId"];
            };
            cookie?: never;
        };
        /**
         * Verschlüsselte Exportdatei herunterladen (005 FR-012, FR-013)
         * @description Beliebig oft bis expiresAt; jeder Download erzeugt EXPORT_DOWNLOADED.
         */
        get: operations["downloadExport"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/contribution": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Auswahl für die Lastschriftdatei (009 FR-008 bis FR-012)
         * @description Laufendes und vorheriges Wirtschaftsjahr mit dem Prämiensatz, den höchstens zwei neuesten
         *     gültigen Formatversionen und den bisher erzeugten Dateien; dazu der früheste und späteste
         *     Fälligkeitstag und die maskierten Gläubigerdaten. Ein offener Hinweis auf geänderte
         *     Gläubigerdaten sperrt die Erzeugung, bis eine andere Person als die ändernde ihn bestätigt.
         */
        get: operations["getContribution"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/contribution/preview": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Vorschau mit Summen und Liste der Mandate ohne Lastschrift (009 FR-013 bis FR-016)
         * @description Erzeugt das Sicherheitsereignis CONTRIBUTION_PREVIEWED; speichert nichts sonst. Es zählt der
         *     Stand am Bezugstag, mindestens der Stand am Stichtag des Wirtschaftsjahres (027 FR-001 bis
         *     FR-005). Ein Bezugstag außerhalb der zulässigen Tage: 422 am Feld referenceDate mit
         *     OUT_OF_RANGE und CONTRIBUTION_REJECTED.
         */
        post: operations["previewContribution"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/contribution/file": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Lastschriftdatei erzeugen (erneute Anmeldung ≤ 5 min; 009 FR-017 bis FR-022)
         * @description Liefert die Datei direkt; VERA speichert sie nicht, nur Zeitpunkt, Person, Version,
         *     Fälligkeit, Anzahl, Summe und SHA-256 (3 Jahre). Eine weitere Datei für ein
         *     Wirtschaftsjahr, das sich mit dem gewählten überschneidet, braucht confirmRepeat true. expected bringt Anzahl und Summen der zuletzt
         *     gezeigten Vorschau mit; fehlt es: 422 am Feld expected (027 FR-021). Ereignis
         *     CONTRIBUTION_FILE_CREATED.
         */
        post: operations["createContributionFile"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/contribution/creditor-review": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Geänderte Gläubigerdaten geprüft (vier Augen; 009 FR-007)
         * @description Nicht durch die Person, die geändert hat. Ereignis CREDITOR_CHANGE_CONFIRMED.
         */
        post: operations["reviewCreditor"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/contribution/settings": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Beitragseinstellungen mit vollständiger IBAN (009 FR-004 bis FR-006) */
        get: operations["getContributionSettings"];
        /**
         * Beitragseinstellungen ersetzen (erneute Anmeldung ≤ 5 min; 009 FR-004 bis FR-007, 027 FR-006 bis FR-008, FR-023)
         * @description Ohne Unterschied bleibt alles unverändert. Sonst Verlaufseintrag und Ereignis
         *     CONTRIBUTION_SETTINGS_CHANGED (kind CREDITOR bei geänderter Gläubiger-ID oder IBAN, sonst
         *     SETTINGS). Eine geänderte Gläubiger-ID oder IBAN sperrt die Erzeugung, bis eine andere
         *     Person bestätigt. Fehlercodes je Feld: version REQUIRED, OUT_OF_RANGE;
         *     creditor.id REQUIRED, INVALID; creditor.name REQUIRED, TOO_LONG, INVALID_CHARACTERS;
         *     creditor.iban REQUIRED und die Codes der IBAN-Prüfung (007); creditor.bic INVALID;
         *     fiscalYearStart REQUIRED, INVALID; remittance REQUIRED, TOO_LONG, INVALID_CHARACTERS;
         *     premiumRates REQUIRED, TOO_MANY; premiumRates[i] REQUIRED; premiumRates[i].perMille
         *     REQUIRED, INVALID, OUT_OF_RANGE; premiumRates[i].note TOO_LONG, INVALID_CHARACTERS;
         *     premiumRates[i].validFrom REQUIRED, INVALID, OUT_OF_RANGE, OVERLAP;
         *     premiumRates[i].validUntil INVALID, OUT_OF_RANGE, BEFORE_START; formatVersions REQUIRED,
         *     INCOMPLETE; formatVersions[i].code REQUIRED, UNKNOWN, DUPLICATE; reductionCutoffs REQUIRED
         *     (fehlt oder leer), TOO_MANY; reductionCutoffs[i] REQUIRED; reductionCutoffs[i].month REQUIRED,
         *     OUT_OF_RANGE; reductionCutoffs[i].day INVALID (gibt es nicht in jedem Jahr);
         *     reductionCutoffs[i].validFrom, validUntil und note wie bei premiumRates[i].
         */
        put: operations["changeContributionSettings"];
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/contribution/history": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Änderungsverlauf der Beitragseinstellungen, neueste zuerst (009 FR-006) */
        get: operations["getContributionHistory"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/contribution/creditor-review": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Geänderte Gläubigerdaten als Administrator geprüft (vier Augen; 009 FR-007) */
        post: operations["reviewCreditorAsAdministrator"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/questions": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Eigene Fragen an die Geschäftsstelle (050 FR-004)
         * @description Zuletzt geänderte zuerst, 50 je Seite.
         */
        get: operations["listQuestions"];
        put?: never;
        /**
         * Frage an die Geschäftsstelle stellen (050 FR-001 bis FR-005)
         * @description Ein Mandat, das kein eigenes mit abgeschlossener Version ist, wird immer gleich abgewiesen. Höchstens 20 Fragen je Tag.
         */
        post: operations["askQuestion"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/questions/count": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Zahl der eigenen Fragen mit Neuem von der Geschäftsstelle (050 FR-014) */
        get: operations["countUnreadQuestions"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/questions/{questionId}": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID einer Frage an die Geschäftsstelle (050) */
                questionId: components["parameters"]["QuestionId"];
            };
            cookie?: never;
        };
        /**
         * Eigene Frage mit allen Beiträgen (050 FR-004, FR-014)
         * @description Danach gilt sie als gelesen.
         */
        get: operations["getQuestion"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/questions/{questionId}/entries": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID einer Frage an die Geschäftsstelle (050) */
                questionId: components["parameters"]["QuestionId"];
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Zur eigenen Frage weiterschreiben (050 FR-011, FR-015) */
        post: operations["replyToQuestion"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/questions/{questionId}/completion": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID einer Frage an die Geschäftsstelle (050) */
                questionId: components["parameters"]["QuestionId"];
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Eigene Frage endgültig abschließen (050 FR-013) */
        post: operations["closeQuestion"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/office/questions": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Fragen der Vertrauenspersonen (050 FR-006)
         * @description WAITING: am längsten wartende zuerst; ANSWERED und CLOSED: neueste zuerst. 50 je Seite. Der Lesezugriff ist vor der Antwort protokolliert (050 FR-018).
         */
        get: operations["listOfficeQuestions"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/office/questions/count": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Zahl der wartenden Fragen für das Menü (050 FR-009)
         * @description Nennt keine Frage und wird nicht als Lesezugriff protokolliert.
         */
        get: operations["countWaitingQuestions"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/office/questions/{questionId}": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID einer Frage an die Geschäftsstelle (050) */
                questionId: components["parameters"]["QuestionId"];
            };
            cookie?: never;
        };
        /**
         * Frage mit allen Beiträgen und Telefonnummer (050 FR-007)
         * @description Der Lesezugriff ist vor der Antwort protokolliert.
         */
        get: operations["getOfficeQuestion"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/office/questions/{questionId}/entries": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID einer Frage an die Geschäftsstelle (050) */
                questionId: components["parameters"]["QuestionId"];
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Frage beantworten, auch OFFICE_CLERK (050 FR-008, FR-011, FR-015) */
        post: operations["answerQuestion"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/office/questions/{questionId}/completion": {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID einer Frage an die Geschäftsstelle (050) */
                questionId: components["parameters"]["QuestionId"];
            };
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Beantwortete Frage endgültig abschließen, auch OFFICE_CLERK (050 FR-008, FR-013) */
        post: operations["closeOfficeQuestion"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/office/position-proposals": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Vorschläge aller Vertrauenspersonen (048 FR-005)
         * @description Nur OFFICE_MANAGER oder ADMINISTRATOR, wie alle Pfade unter /api/office/position-proposals und /api/office/other-positions. OPEN: älteste zuerst; DECIDED: neueste zuerst. 50 je Seite.
         */
        get: operations["listProposals"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/office/position-proposals/count": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Zahl der offenen Vorschläge für das Menü (048 FR-012) */
        get: operations["countOpenProposals"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/office/position-proposals/templates": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Gültige Vorlagen zum Zusammenführen und Zuordnen (048 FR-007, FR-017) */
        get: operations["listAssignableTemplates"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/office/position-proposals/{proposalId}/acceptance": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Annehmen: neue Vorlage, Position zugeordnet (048 FR-006, FR-009)
         * @description Fehlercodes wie beim Anlegen einer Vorlage (037).
         */
        post: operations["acceptProposal"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/office/position-proposals/{proposalId}/merge": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Mit einer gültigen Vorlage zusammenführen (048 FR-007, FR-009)
         * @description 422 UNKNOWN am Feld templateId, auch bei einer zurückgezogenen; SUM_MISMATCH bei anderer Summe.
         */
        post: operations["mergeProposal"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/office/position-proposals/{proposalId}/rejection": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Mit Begründung ablehnen (048 FR-008)
         * @description 422 am Feld reason: REQUIRED, TOO_LONG, INVALID_CHARACTERS.
         */
        post: operations["rejectProposal"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/office/other-positions": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /**
         * Freie oder zugeordnete Positionen aller laufenden Mandate (048 FR-013 bis FR-016, FR-020)
         * @description Nennt weder Mandat noch Position. Der Lesezugriff ist vor der Antwort protokolliert (OTHER_POSITIONS_READ); gelingt das nicht: 503. Höchstens 60 je 10 Minuten.
         */
        get: operations["evaluateOtherPositions"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/office/other-positions/assignments": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Zeilen einer vorhandenen oder neuen Vorlage zuordnen (048 FR-017, FR-018)
         * @description Genau eines von templateId und template. Kein Mandat ändert sich. Der Server ordnet zu, was in diesem Moment frei ist.
         */
        post: operations["assignOtherPositions"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/office/other-positions/assignment-removals": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /** Zuordnungen einer Zeile aufheben (048 FR-020) */
        post: operations["removeAssignments"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/position-templates": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Alle Vorlagen mit Version und letzter Änderung (037 FR-001) */
        get: operations["getAdminPositionTemplates"];
        put?: never;
        /**
         * Vorlage anlegen (037 FR-001 bis FR-003)
         * @description Ohne erneute Anmeldung. Verlaufseintrag und Sicherheitsereignis POSITION_TEMPLATES_CHANGED
         *     (Art der Änderung, ohne Titel) in derselben Transaktion. Höchstens 2.000 Vorlagen,
         *     zurückgezogene eingeschlossen: 422 TOO_MANY am Feld templates. Fehlercodes je Feld:
         *     insuredSum REQUIRED, FORMAT, SINGLE_VALUE, KIND_NOT_ALLOWED; kind REQUIRED, FORMAT,
         *     KIND_NOT_ALLOWED; title REQUIRED, LENGTH, INVALID_CHARACTERS, DUPLICATE (gültige Vorlage mit
         *     gleichem Titel in derselben Summe und Gruppe); group FORMAT, KIND_NOT_ALLOWED; machineType,
         *     vehicleType und measureUnit FORMAT, NOT_ALLOWED; cropType REQUIRED, FORMAT, NOT_ALLOWED.
         */
        post: operations["createPositionTemplate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/position-templates/{templateId}": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        /**
         * Gültige Vorlage ändern (037 FR-001, FR-013)
         * @description Ersetzt alle Merkmale; ein fehlendes Merkmal entfällt. Ohne Unterschied bleibt alles
         *     unverändert. Fehlercodes wie beim Anlegen, dazu version REQUIRED.
         */
        put: operations["changePositionTemplate"];
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/position-templates/{templateId}/withdrawal": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Vorlage zurückziehen (037 FR-004)
         * @description Sie steht nicht mehr zur Auswahl; Positionen behalten sie als Herkunft. Schon zurückgezogen: 200 ohne Wirkung.
         */
        post: operations["withdrawPositionTemplate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/position-templates/{templateId}/restoration": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Zurückgezogene Vorlage wieder aufnehmen (037 FR-004)
         * @description Gibt es inzwischen eine gültige Vorlage mit gleichem Titel in derselben Summe und Gruppe: 422 DUPLICATE am Feld title. Schon gültig: 200 ohne Wirkung.
         */
        post: operations["restorePositionTemplate"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/position-templates/legacy-list": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        get?: never;
        put?: never;
        /**
         * Vorlagen des Altsystems übernehmen (037 FR-016)
         * @description Legt die fehlenden Vorlagen an, ohne Rumpf. Geänderte und zurückgezogene bleiben, wie sie
         *     sind; gleichnamige gültige Vorlagen werden nicht verdoppelt. Würden es mehr als 2.000: 422
         *     TOO_MANY am Feld templates, dann wird keine übernommen. Fehlt keine, entsteht kein Verlauf.
         */
        post: operations["adoptLegacyPositionTemplates"];
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
    "/api/admin/position-templates/history": {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        /** Änderungsverlauf des Katalogs, neueste zuerst (037 FR-014) */
        get: operations["getPositionTemplateHistory"];
        put?: never;
        post?: never;
        delete?: never;
        options?: never;
        head?: never;
        patch?: never;
        trace?: never;
    };
}
export type webhooks = Record<string, never>;
export interface components {
    schemas: {
        /** @description Kontakt für Fragen zum Zugang (006 FR-005); mindestens eins aus email und phone */
        AccessContact: {
            label: string;
            email?: string;
            phone?: string;
        };
        /** @description Angaben bei der Anlage (006 research R5); Positivliste, NFC */
        OrganisationInput: {
            name: string;
            shortName: string;
            accessContact: components["schemas"]["AccessContact"];
        };
        /** @description Angaben bei einer Änderung mit dem gelesenen Versionsstand (006 FR-012) */
        OrganisationChange: {
            name: string;
            shortName: string;
            accessContact: components["schemas"]["AccessContact"];
            /** Format: int64 */
            version: number;
        };
        /** @description Öffentliche Angaben der Organisation (006 FR-009) */
        PublicOrganisation: {
            name: string;
            shortName: string;
            accessContact: components["schemas"]["AccessContact"];
            /** @description SHA-256 des Programm-Logos für die Adresse /api/organisation/logo?v=…; fehlt ohne Logo (022 FR-007) */
            programLogo?: string;
        };
        /** @description Angaben für Administratoren mit Version und letzter Änderung (006 US3) */
        AdminOrganisation: {
            name: string;
            shortName: string;
            accessContact: components["schemas"]["AccessContact"];
            /** Format: int64 */
            version: number;
            /** Format: date-time */
            createdAt: string;
            /** Format: date-time */
            lastChangedAt: string;
            /** @description Benutzerkennung */
            lastChangedBy: string;
            /** @description true, solange ein anderer Administrator die Angaben geändert hat und der angemeldete Administrator die Prüfung nicht bestätigt hat (Hinweis zu R-19) */
            reviewPending: boolean;
        };
        /** @description Ein heute gültiger Satz mit dem Zeitraum, aus dem er stammt */
        VatRate: {
            rate: components["schemas"]["VatRatePercent"];
            label: string;
            note?: string;
            preselected: boolean;
            /** Format: date */
            validFrom: string;
            /**
             * Format: date
             * @description fehlt bei offenem Ende
             */
            validUntil?: string;
        };
        /** @description Prozentwert 1 bis 50 mit höchstens einer Nachkommastelle, ohne „.0“ (013) */
        LimitPercent: string;
        SumLimits: {
            clearanceMaxPercent: components["schemas"]["LimitPercent"];
            harvestClearanceMinPercent: components["schemas"]["HarvestPercent"];
            harvestClearanceMaxPercent: components["schemas"]["HarvestPercent"];
            versionValidFromMonths: components["schemas"]["VersionValidFromMonths"];
            tractorValueLimit: components["schemas"]["TotalAmount"];
            maxPositions: components["schemas"]["MaxPositions"];
            firstMandateNumber: components["schemas"]["FirstMandateNumber"];
            /** @description Höchstens so viele Tage darf die Aushändigung vor dem Abschluss von Version 1 liegen, heute gültiger Wert (033 FR-007, FR-010) */
            documentsHandoverDays: number;
        };
        /** @description Höchstzahl der Positionen je Mandat (024, Jochen 2026-12-23); 100 bis 10000, Voreinstellung 5000 */
        MaxPositions: number;
        /** @description Erste Nummer neuer Mandate (024, Jochen 2026-12-23); 10000 bis 99999, Voreinstellung 30000. Aus dem Altsystem übernommene Mandate behalten ihre Nummer; der Zähler bleibt über jeder vergebenen oder übernommenen Nummer. */
        FirstMandateNumber: number;
        /** @description Höchstens so viele Monate darf „gültig ab“ einer Version ab Version 2 in der Zukunft liegen (020 FR-019); 1 bis 36, Voreinstellung 12 */
        VersionValidFromMonths: number;
        /** @description Spanne der Aufräumarbeiten im Erntewert, 0 bis 100 mit höchstens einer Nachkommastelle, ohne „.0“ (014 FR-012) */
        HarvestPercent: string;
        AdminSumLimits: {
            clearanceMaxPercent: components["schemas"]["LimitPercent"];
            harvestClearanceMinPercent: components["schemas"]["HarvestPercent"];
            harvestClearanceMaxPercent: components["schemas"]["HarvestPercent"];
            versionValidFromMonths: components["schemas"]["VersionValidFromMonths"];
            tractorValueLimit: components["schemas"]["TotalAmount"];
            maxPositions: components["schemas"]["MaxPositions"];
            firstMandateNumber: components["schemas"]["FirstMandateNumber"];
            /** Format: int64 */
            version: number;
            /** Format: date-time */
            lastChangedAt?: string;
            lastChangedBy?: string;
        };
        SumLimitsChange: {
            clearanceMaxPercent: string;
            harvestClearanceMinPercent: string;
            harvestClearanceMaxPercent: string;
            /** @description 1 bis 36 (020 FR-019); fehlt: gespeicherter Wert bleibt */
            versionValidFromMonths?: number;
            /** @description Grenze „Schlepper über …“ (021 FR-017), 0.01 bis 10000000.00; fehlt: gespeicherter Wert bleibt */
            tractorValueLimit?: string;
            /** @description 100 bis 10000 (024); fehlt: gespeicherter Wert bleibt */
            maxPositions?: number;
            /** @description 10000 bis 99999 (024); fehlt: gespeicherter Wert bleibt */
            firstMandateNumber?: number;
            /** Format: int64 */
            version: number;
        };
        /** @description Briefkopf und feste Texte des Versicherungsscheins (021 FR-011, FR-018) */
        AdminLetterhead: {
            website?: string | null;
            managerName?: string | null;
            officeAddress?: string | null;
            officePhone?: string | null;
            chairman?: string | null;
            board?: string | null;
            bankAccountHolder?: string | null;
            bankIban?: string | null;
            bankName?: string | null;
            mutualityText: string;
            taxNoticeText: string;
            receiptText: string;
            /** Format: int64 */
            version: number;
            /** Format: date-time */
            lastChangedAt?: string;
            lastChangedBy?: string;
        };
        LetterheadChange: {
            website?: string | null;
            managerName?: string | null;
            officeAddress?: string | null;
            officePhone?: string | null;
            chairman?: string | null;
            board?: string | null;
            bankAccountHolder?: string | null;
            bankIban?: string | null;
            bankName?: string | null;
            mutualityText: string;
            taxNoticeText: string;
            receiptText: string;
            /** Format: int64 */
            version: number;
        };
        /** @description Eingaben für das Probedokument (021 FR-020) mit optionalem ausgewähltem Logo (022 FR-004) */
        LetterheadSample: {
            website?: string | null;
            managerName?: string | null;
            officeAddress?: string | null;
            officePhone?: string | null;
            chairman?: string | null;
            board?: string | null;
            bankAccountHolder?: string | null;
            bankIban?: string | null;
            bankName?: string | null;
            mutualityText: string;
            taxNoticeText: string;
            receiptText: string;
            /** Format: int64 */
            version: number;
            certificateLogo?: {
                type: components["schemas"]["LogoType"];
                /** @description Die ausgewählte Datei */
                content: string;
            };
        };
        /** @enum {string} */
        LogoType: "PNG" | "SVG";
        /** @description Ein Logo ohne Bild (022 data-model Logo); ohne type ist kein Logo gespeichert */
        AdminLogo: {
            type?: components["schemas"]["LogoType"];
            width?: number;
            height?: number;
            bytes?: number;
            sha256?: string;
            /** Format: int64 */
            version: number;
            /** Format: date-time */
            lastChangedAt?: string;
            lastChangedBy?: string;
        };
        AdminLogos: {
            program: components["schemas"]["AdminLogo"];
            certificate: components["schemas"]["AdminLogo"];
            settings: {
                maxBytes: number;
                /** Format: int64 */
                version: number;
                /** Format: date-time */
                lastChangedAt?: string;
                lastChangedBy?: string;
            };
        };
        /** @description Ergebnis einer erfolgreichen Prüfung (022 FR-001) */
        LogoCheck: {
            type: components["schemas"]["LogoType"];
            width: number;
            height: number;
            bytes: number;
        };
        /** @enum {string} */
        DraftForm: "MANDATE_CREATE" | "MANDATE_EDIT" | "BUILDING" | "POSITION" | "POSITION_GROUP";
        /** @description Flache Formularwerte (025 research R3); Positivliste und Höchstlängen je Formular auf dem Server */
        DraftValues: {
            [key: string]: string | boolean;
        };
        DraftInput: {
            form: components["schemas"]["DraftForm"];
            /** @description Pflicht außer bei MANDATE_CREATE */
            mandateId?: components["schemas"]["RandomId"] | null;
            /** @description Gebäude */
            objectId?: components["schemas"]["RandomId"] | null;
            /**
             * Format: int64
             * @description version des Mandats
             */
            baseVersion?: number | null;
            values: components["schemas"]["DraftValues"];
        };
        DraftSaved: {
            id: components["schemas"]["RandomId"];
            /** Format: date-time */
            savedAt: string;
        };
        /** @enum {string} */
        DraftState: "OPEN" | "SAVED" | "MANDATE_ARCHIVED" | "OBJECT_DELETED";
        DraftSummary: {
            id: components["schemas"]["RandomId"];
            form: components["schemas"]["DraftForm"];
            mandateId?: components["schemas"]["RandomId"] | null;
            objectId?: components["schemas"]["RandomId"] | null;
            /** @description null bei MANDATE_CREATE */
            mandateNumber?: number | null;
            /** @description Anzeige „Firma, Vorname Nachname“ aus dem Mandat; bei MANDATE_CREATE aus dem Entwurf, null wenn leer */
            policyholder?: string | null;
            /** @description Titel der Position bzw. Name des Gebäudes oder der Gruppe */
            subject?: string | null;
            state: components["schemas"]["DraftState"];
            /** Format: date-time */
            savedAt: string;
            /** @description nur bei MANDATE_CREATE ohne Bindung; volle Tage seit savedAt (FR-006) */
            unchangedDays?: number | null;
        };
        DraftList: {
            drafts: components["schemas"]["DraftSummary"][];
        };
        Draft: {
            id: components["schemas"]["RandomId"];
            form: components["schemas"]["DraftForm"];
            mandateId?: components["schemas"]["RandomId"] | null;
            objectId?: components["schemas"]["RandomId"] | null;
            state: components["schemas"]["DraftState"];
            /** Format: date-time */
            savedAt: string;
            /** Format: int64 */
            baseVersion?: number | null;
            /** @description Mandat seit baseVersion gespeichert (FR-008) */
            mandateChanged: boolean;
            values: components["schemas"]["DraftValues"];
        };
        DraftCount: {
            count: number;
            /** @description Entwürfe für nie gespeicherte neue Mandate (FR-005) */
            newMandates: number;
            /** @description Entwürfe im Zustand OPEN */
            open: number;
        };
        /** @description Nur bei einem Entwurf für ein neues Mandat oder Objekt; sonst leer ({}) */
        DraftBinding: {
            mandateId?: components["schemas"]["RandomId"];
            objectId?: components["schemas"]["RandomId"] | null;
        };
        LegacyImportStatus: {
            enabled: boolean;
        };
        LegacyImportSetting: {
            enabled: boolean;
            /** @description Ob im Betrieb ein Schlüssel konfiguriert ist */
            keyConfigured: boolean;
            /** Format: int64 */
            version: number;
            /** Format: date-time */
            lastChangedAt?: string;
            lastChangedBy?: string;
        };
        LegacyImportSettingChange: {
            enabled: boolean;
            /** Format: int64 */
            version: number;
        };
        /** @description Hinweis oder Fehler der Vorschau (024 data-model.md); detail nur für die Vertrauensperson */
        LegacyMessage: {
            /**
             * @description Hinweise: OPTIONAL_OMITTED, POSITION_DETAIL_OMITTED, GROUP_NAME_OMITTED, UNKNOWN_ARTICLE,
             *     SINGLE_ITEM_REVIEW, HARVEST_NOT_CALCULATED, HARVEST_AMOUNT_DIFFERS, TOTAL_DIFFERS,
             *     ROWS_WITHOUT_ARTICLE, ZERO_ROWS_IGNORED, FIRST_NAME_ONLY. Fehler: FILE_UNREADABLE, NOT_ONE_MANDATE,
             *     INVALID_FIELDS, UNKNOWN_SUM, NOTES_TOO_LONG, TOO_LARGE, TOO_MANY_POSITIONS,
             *     TOO_MANY_GROUPS, CONTENT_TOO_LARGE, NUMBER_TWICE_IN_PACKAGE, NUMBER_TAKEN, NOT_REPLACEABLE und die Status
             *     DUPLICATE_OWN_OPEN, DUPLICATE_OWN_CLOSED bei IMPORT
             */
            code: string;
            /** @description Feldname, Bezeichnung oder Beträge */
            detail?: string;
        };
        LegacyPreviewEntry: {
            /** @description SHA-256 der verschlüsselten Datei */
            entryId: string;
            /** @description Nur für die Anzeige */
            entryName: string;
            /** @enum {string} */
            status: "IMPORTABLE" | "DUPLICATE_OWN_OPEN" | "DUPLICATE_OWN_CLOSED" | "NUMBER_TAKEN" | "REJECTED";
            needsMandateNumber: boolean;
            needsValidFrom: boolean;
            mandateNumber?: number | null;
            policyholderName?: string | null;
            totalSumNew?: components["schemas"]["TotalAmount"] | null;
            lastPrintTotal?: components["schemas"]["TotalAmount"] | null;
            /** Format: date */
            validFrom?: string | null;
            positionCount: number;
            notes: components["schemas"]["LegacyMessage"][];
            errors: components["schemas"]["LegacyMessage"][];
        };
        LegacyPreview: {
            entries: components["schemas"]["LegacyPreviewEntry"][];
            /** @description Übersprungene Einträge des Pakets */
            skipped: string[];
        };
        LegacyAssignment: {
            entryId: string;
            mandateNumber: number;
        };
        LegacyDecision: {
            entryId: string;
            /** @enum {string} */
            action: "IMPORT" | "SKIP" | "REPLACE";
            /**
             * Format: date
             * @description Pflicht bei needsValidFrom
             */
            validFrom?: string;
            /** @description Nur bei needsMandateNumber */
            mandateNumber?: number;
            /** @description Nur bei needsMandateNumber und ohne mandateNumber */
            newNumber?: boolean;
        };
        LegacyImportResult: {
            entryId: string;
            /** @enum {string} */
            outcome: "IMPORTED" | "REPLACED" | "SKIPPED" | "REJECTED";
            mandateId?: components["schemas"]["RandomId"];
            errors: components["schemas"]["LegacyMessage"][];
        };
        LegacyImportResults: {
            results: components["schemas"]["LegacyImportResult"][];
        };
        /** @description Problem mit Grund der Ablehnung eines Pakets (024 FR-012) */
        LegacyProblem: {
            status: number;
            code: string;
            /** @enum {string} */
            reason?: "TOO_MANY_ENTRIES" | "TOO_LARGE_UNPACKED" | "SUSPICIOUS_RATIO" | "NOT_A_ZIP" | "NO_VERA_FILES";
            correlationId?: string;
        };
        LogoSettingsChange: {
            maxBytes: number;
            /** Format: int64 */
            version: number;
        };
        /** @description Eine Fassung der Regeln für Einzelstücke (019 data-model SingleItemRulesPeriod) */
        SingleItemRules: {
            valueLimit: components["schemas"]["TotalAmount"];
            outsideSharePercent: components["schemas"]["HarvestPercent"];
            depreciationPercent: components["schemas"]["HarvestPercent"];
            floor: components["schemas"]["TotalAmount"];
        };
        SingleItemRulesPeriod: {
            /** Format: date */
            validFrom: string;
            /**
             * Format: date
             * @description fehlt beim letzten
             */
            validUntil?: string;
            valueLimit: components["schemas"]["TotalAmount"];
            outsideSharePercent: components["schemas"]["HarvestPercent"];
            depreciationPercent: components["schemas"]["HarvestPercent"];
            floor: components["schemas"]["TotalAmount"];
        };
        AdminSingleItemRules: {
            /** @description lückenlos ab 1900-01-01, aufsteigend, der letzte offen */
            periods: components["schemas"]["SingleItemRulesPeriod"][];
            /** Format: int64 */
            version: number;
            /** Format: date-time */
            lastChangedAt?: string;
            lastChangedBy?: string;
        };
        SingleItemRulesPeriodInput: {
            validFrom?: string | null;
            validUntil?: string | null;
            valueLimit?: string | null;
            outsideSharePercent?: string | null;
            depreciationPercent?: string | null;
            floor?: string | null;
        };
        SingleItemRulesChange: {
            periods: components["schemas"]["SingleItemRulesPeriodInput"][];
            /** Format: int64 */
            version: number;
        };
        /** @description Ab validFrom, bis der nächste Eintrag beginnt, darf die Aushändigung höchstens days Tage vor dem Abschluss von Version 1 liegen (033 FR-010) */
        HandoverRulesPeriod: {
            /** Format: date */
            validFrom: string;
            days: number;
        };
        AdminHandoverRules: {
            /** @description aufsteigend, der erste ab 1900-01-01 */
            periods: components["schemas"]["HandoverRulesPeriod"][];
            /** Format: int64 */
            version: number;
            /** Format: date-time */
            lastChangedAt?: string;
            lastChangedBy?: string;
        };
        HandoverRulesPeriodInput: {
            validFrom?: string | null;
            days?: number | null;
        };
        HandoverRulesChange: {
            periods: components["schemas"]["HandoverRulesPeriodInput"][];
            /** Format: int64 */
            version: number;
        };
        /** @description Ab validFrom, bis der nächste Eintrag beginnt, sind Summen years Jahre nach dem Abschluss der letzten Version, yearsAfterReview Jahre nach einer Überprüfung ohne Änderung oder ab einer Abweichung des Erntewerts von harvestDeviationPercent zu überprüfen (040 FR-010) */
        SumReviewRulesPeriod: {
            /** Format: date */
            validFrom: string;
            years: number;
            yearsAfterReview: number;
            harvestDeviationPercent: number;
        };
        AdminSumReviewRules: {
            /** @description aufsteigend, der erste ab 1900-01-01 */
            periods: components["schemas"]["SumReviewRulesPeriod"][];
            /** Format: int64 */
            version: number;
            /** Format: date-time */
            lastChangedAt?: string;
            lastChangedBy?: string;
        };
        SumReviewRulesPeriodInput: {
            validFrom?: string | null;
            years?: number | null;
            yearsAfterReview?: number | null;
            harvestDeviationPercent?: number | null;
        };
        SumReviewRulesChange: {
            periods: components["schemas"]["SumReviewRulesPeriodInput"][];
            /** Format: int64 */
            version: number;
        };
        /** @description Beginnt die Frist des Erwerbers ab validFrom und vor dem nächsten Eintrag, dauert sie months Monate (042 FR-018) */
        AcquirerTerminationRulesPeriod: {
            /** Format: date */
            validFrom: string;
            months: number;
        };
        AdminAcquirerTerminationRules: {
            /** @description aufsteigend, der erste ab 1900-01-01 */
            periods: components["schemas"]["AcquirerTerminationRulesPeriod"][];
            /** Format: int64 */
            version: number;
            /** Format: date-time */
            lastChangedAt?: string;
            lastChangedBy?: string;
        };
        AcquirerTerminationRulesPeriodInput: {
            validFrom?: string | null;
            months?: number | null;
        };
        AcquirerTerminationRulesChange: {
            periods: components["schemas"]["AcquirerTerminationRulesPeriodInput"][];
            /** Format: int64 */
            version: number;
        };
        /** @description Häufige Frage mit Antwort; reiner Text (038 FR-003, FR-006) */
        FaqEntry: {
            topic: string;
            question: string;
            /** @description Zeilenumbrüche erlaubt */
            answer: string;
        };
        Faq: {
            /** @description in der Reihenfolge der Verwaltung */
            entries: components["schemas"]["FaqEntry"][];
        };
        AdminFaq: {
            entries: components["schemas"]["FaqEntry"][];
            /** Format: int64 */
            version: number;
            /** Format: date-time */
            lastChangedAt?: string;
            lastChangedBy?: string;
        };
        FaqEntryInput: {
            topic?: string | null;
            question?: string | null;
            answer?: string | null;
        };
        FaqChange: {
            entries: components["schemas"]["FaqEntryInput"][];
            /** Format: int64 */
            version: number;
        };
        /**
         * @description Produktinformationsblatt, Beratungsprotokoll, Empfangsbestätigung, Datenschutzinformation, SEPA-Lastschriftmandat (041 FR-001)
         * @enum {string}
         */
        AnnexKind: "PRODUCT_INFORMATION" | "CONSULTATION_RECORD" | "RECEIPT" | "PRIVACY_NOTICE" | "SEPA_MANDATE";
        AnnexTextVersion: {
            number: number;
            /** Format: date-time */
            publishedAt: string;
        };
        /** @description Genau eines von text und sheet; sheet nur beim Produktinformationsblatt (043 FR-013) */
        AnnexText: {
            number: number;
            /** Format: date-time */
            publishedAt: string;
            text?: string;
            sheet?: components["schemas"]["ProductSheet"];
        };
        AnnexTextState: {
            kind: components["schemas"]["AnnexKind"];
            /** @description Die geltende Fassung oder null */
            current: components["schemas"]["AnnexText"] | null;
            /** @description Alle Fassungen ohne Text, neueste zuerst */
            versions: components["schemas"]["AnnexTextVersion"][];
        };
        AnnexTexts: {
            annexes: components["schemas"]["AnnexTextState"][];
        };
        /** @description Beim Produktinformationsblatt mit sheet, sonst mit text (043 FR-013) */
        AnnexTextChange: {
            version: number;
            text?: string;
            sheet?: components["schemas"]["ProductSheet"];
        };
        /** @description Beim Produktinformationsblatt mit sheet, sonst mit text (043 FR-013) */
        AnnexSample: {
            text?: string;
            sheet?: components["schemas"]["ProductSheet"];
        };
        /**
         * @description Informationsblatt zu Versicherungsprodukten nach der Durchführungsverordnung (EU) 2017/1469 (043
         *     FR-010 bis FR-012). In den neun Abschnitten ab type: Leerzeile trennt Absätze, "# " beginnt eine
         *     Zwischenüberschrift, "- " einen Punkt mit dem Zeichen des Abschnitts, "+ " eine wählbare
         *     Zusatzleistung ohne Zeichen.
         */
        ProductSheet: {
            /** @description Name, Sitz und Mitgliedstaat; einzeilig */
            company: string;
            /** @description Aufsichtsrechtlicher Status; einzeilig */
            status: string;
            /** @description Aufsichtsbehörde mit Anschrift; einzeilig */
            authority: string;
            /** @description einzeilig */
            product: string;
            /** @description Hinweis auf die vollständigen Informationen, höchstens 10 Zeilen */
            notice: string;
            /** @description Um welche Art von Versicherung handelt es sich? */
            type: string;
            /** @description Was ist versichert? Mindestens ein Punkt */
            insured: string;
            /** @description Was ist nicht versichert? Mindestens ein Punkt */
            notInsured: string;
            /** @description Gibt es Deckungsbeschränkungen? Mindestens ein Punkt */
            restrictions: string;
            /** @description Wo bin ich versichert? Mindestens ein Punkt */
            area: string;
            /** @description Welche Verpflichtungen habe ich? */
            obligations: string;
            /** @description Wann und wie zahle ich? */
            payment: string;
            /** @description Wann beginnt und endet die Deckung? */
            term: string;
            /** @description Wie kann ich den Vertrag kündigen? */
            cancellation: string;
        };
        LicenceNumber: {
            number: string | null;
            /** Format: int64 */
            version: number;
            /** Format: date-time */
            lastChangedAt?: string;
            lastChangedBy?: string;
        };
        LicenceNumberChange: {
            number: string | null;
            /** Format: int64 */
            version: number;
        };
        ReferenceYield: {
            /** @enum {string} */
            culture: "GRAIN" | "POTATOES" | "SUGAR_BEET" | "SILAGE_MAIZE" | "FORAGE";
            harvestYear: number;
            /** @description dt/ha */
            yieldPerHectare: string;
        };
        ReferencePriceIssue: {
            issueMonth: string;
            calendarWeek: number;
            /** Format: date */
            editedOn?: string | null;
            /** Format: date-time */
            adoptedAt: string;
            /** @description €/dt netto aus dem LfL-Preistelegramm */
            prices: {
                WHEAT_BREAD?: string;
                MALTING_BARLEY?: string;
                FEED_BARLEY?: string;
                GRAIN_MAIZE?: string;
                RAPESEED?: string;
                SOYBEANS?: string;
            };
        };
        ReferenceValues: {
            yields: components["schemas"]["ReferenceYield"][];
            prices?: components["schemas"]["ReferencePriceIssue"] | null;
        };
        ReferenceSourceStatus: {
            /** @enum {string} */
            source: "YIELDS" | "PRICES";
            /** Format: date-time */
            lastAttemptAt?: string | null;
            /**
             * @description NOT_CONFIGURED, solange ausgeschaltet oder ohne Token; null vor dem ersten Versuch
             * @enum {string|null}
             */
            lastOutcome: "ADOPTED" | "UNCHANGED" | "REJECTED" | "UNREACHABLE" | "NOT_CONFIGURED" | null;
            /** Format: date-time */
            lastAdoptedAt?: string | null;
            /** @description nur PRICES: letzte Ausgabe mehr als zwei Monate vor dem laufenden Monat (FR-021) */
            stale: boolean;
            lastRejection?: {
                /** Format: date-time */
                at: string;
                /** @enum {string} */
                reason: "PAGE_CHANGED" | "ROW_MISSING" | "IMPLAUSIBLE" | "TOO_LARGE" | "NOT_PDF" | "OLDER_THAN_CURRENT";
                detail?: string | null;
            } | null;
        };
        AdminReferenceValues: {
            current: components["schemas"]["ReferenceValues"];
            status: components["schemas"]["ReferenceSourceStatus"][];
            priceHistory: components["schemas"]["ReferencePriceIssue"][];
        };
        /** @description Satz in Prozent, 0.1 bis 99.9, höchstens eine Nachkommastelle, z. B. "19" oder "5.5" */
        VatRatePercent: string;
        /** @description Zeitraum einer Satzart, erster und letzter Tag eingeschlossen */
        VatRatePeriod: {
            rate: components["schemas"]["VatRatePercent"];
            /**
             * Format: date
             * @description 1968-01-01 bis 2199-12-31
             */
            validFrom: string;
            /**
             * Format: date
             * @description fehlt bei offenem Ende (gilt, bis ein Ende eingetragen wird)
             */
            validUntil?: string;
        };
        /** @description Satzart (z. B. allgemeiner Satz) mit Zeiträumen ohne Überschneidung */
        VatRateKind: {
            label: string;
            note?: string;
            preselected: boolean;
            /** @description nach erstem Tag geordnet */
            periods: components["schemas"]["VatRatePeriod"][];
        };
        VatRates: {
            rates: components["schemas"]["VatRate"][];
        };
        AdminVatRates: {
            kinds: components["schemas"]["VatRateKind"][];
            /** Format: int64 */
            version: number;
            /** Format: date-time */
            lastChangedAt?: string;
            lastChangedBy?: string;
        };
        VatRatesChange: {
            kinds: {
                label: string;
                note?: string | null;
                preselected: boolean;
                periods: {
                    rate: string;
                    validFrom: string;
                    validUntil?: string | null;
                }[];
            }[];
            /** Format: int64 */
            version: number;
        };
        /** Format: date */
        ContributionDate: string;
        ContributionPeriod: {
            /** Format: date */
            validFrom: string;
            /**
             * Format: date
             * @description null bei offenem Ende
             */
            validUntil: string | null;
        };
        /** @description Prämie in Promille der auf volle 1.000 € aufgerundeten Gesamtsumme neu */
        PremiumRate: components["schemas"]["ContributionPeriod"] & {
            /** @description z. B. "0.6" */
            perMille: string;
            note: string | null;
        };
        MaskedCreditor: {
            /** @description Gläubiger-Identifikationsnummer */
            id: string;
            name: string;
            /** @description bis auf die letzten vier Stellen maskiert */
            iban: string;
            bic: string | null;
        };
        /** @description Offener Hinweis auf geänderte Gläubigerdaten (vier Augen) */
        CreditorNotice: {
            /** Format: int64 */
            creditorVersion: number;
            /** Format: date-time */
            changedAt: string | null;
            changedBy: string | null;
            before: components["schemas"]["MaskedCreditor"] | null;
            after: components["schemas"]["MaskedCreditor"] | null;
        };
        FiscalYear: {
            /** Format: date */
            start: string;
            /** Format: date */
            end: string;
            /** @description z. B. "2026" oder "2026/27" */
            label: string;
        };
        /** @description Eine erzeugte Datei (die Datei selbst wird nicht gespeichert) */
        ContributionRun: {
            /** Format: date-time */
            createdAt: string;
            createdBy: string;
            formatVersion: string;
            /** Format: date */
            dueDate: string;
            debitCount: number;
            /** @description Euro mit zwei Nachkommastellen */
            debitSum: string;
            listCount: number;
            perMille: string;
            sha256: string;
            repeatConfirmed: boolean;
            /**
             * Format: date
             * @description Bezugstag (027); null bei Dateien aus der Zeit davor, dort zählte der Tag der Erzeugung
             */
            referenceDate: string | null;
            /**
             * Format: date
             * @description Stichtag für Reduzierungen (027); null bei Dateien aus der Zeit davor
             */
            reductionCutoff: string | null;
            /** @description Mandate mit höherer beitragsrelevanter Summe (027) */
            raisedCount: number | null;
            /** @description bei der Erzeugung archivierte Mandate (027) */
            archivedCount: number | null;
        };
        ContributionYear: components["schemas"]["FiscalYear"] & {
            premiumRate: components["schemas"]["PremiumRate"] | null;
            /**
             * Format: date
             * @description Stichtag für Reduzierungen in diesem Jahr (027 FR-007)
             */
            reductionCutoff: string | null;
            /** @description höchstens die zwei neuesten im Jahr und heute gültigen, neueste zuerst */
            formatVersions: string[];
            runs: components["schemas"]["ContributionRun"][];
        };
        ContributionOverview: {
            /**
             * Format: date
             * @description zugleich der späteste Bezugstag
             */
            today: string;
            /**
             * Format: date
             * @description erster Tag des vorigen Wirtschaftsjahres (027 FR-018)
             */
            earliestReferenceDate: string;
            /**
             * Format: date
             * @description letzter Tag des vorigen Wirtschaftsjahres (027 FR-018)
             */
            suggestedReferenceDate: string;
            /**
             * Format: date
             * @description zweiter TARGET-Geschäftstag ab heute
             */
            earliestDueDate: string;
            /**
             * Format: date
             * @description heute plus 30 Tage
             */
            latestDueDate: string;
            creditor: components["schemas"]["MaskedCreditor"] | null;
            remittanceExample: string;
            creditorNotice: components["schemas"]["CreditorNotice"] | null;
            creditorChecked: boolean;
            /** @description laufendes, dann vorheriges Wirtschaftsjahr */
            fiscalYears: components["schemas"]["ContributionYear"][];
        };
        ContributionChoice: {
            /** @description Bezugstag: Sein Stand zählt, aus ihm folgt das Wirtschaftsjahr (027 FR-018, FR-019) */
            referenceDate: string;
            formatVersion: string;
            dueDate: string;
            /** @default false */
            confirmRepeat: boolean;
            expected?: components["schemas"]["ContributionExpected"];
        };
        /** @description Anzahl und Summen der zuletzt gezeigten Vorschau; nur für die Datei, dort Pflicht (027 FR-021) */
        ContributionExpected: {
            debitCount: number;
            /** @example 1234.20 */
            debitSum: string;
            listCount: number;
            /** @example 60.00 */
            listSum: string;
        };
        /** @description Mandat ohne Lastschrift; der Beitrag wird in Rechnung gestellt */
        ContributionListEntry: {
            mandateNumber: number;
            policyholder: string;
            street: string;
            houseNumber: string;
            postalCode: string;
            city: string;
            totalInsuredSum: string;
            /** @description beitragsrelevante Summe (027 FR-010); höher als totalInsuredSum nach einer Reduzierung nach dem Stichtag */
            contributionBasis: string;
            contribution: string;
            /** @enum {string} */
            reason: "NO_DIRECT_DEBIT" | "INVALID_BANK_ACCOUNT" | "ZERO_AMOUNT";
        };
        /** @description Mandat, dessen beitragsrelevante Summe höher ist als die Gesamtsumme am Bezugstag (027 FR-009) */
        ContributionRaisedEntry: {
            mandateNumber: number;
            policyholder: string;
            totalInsuredSum: string;
            contributionBasis: string;
            contribution: string;
            /**
             * @description CASH: Barzahler, keine Einzugsermächtigung
             * @enum {string}
             */
            payment: "DIRECT_DEBIT" | "CASH" | "INVALID_BANK_ACCOUNT";
        };
        ContributionPreview: {
            fiscalYear: components["schemas"]["FiscalYear"];
            /** Format: date */
            referenceDate: string;
            /**
             * Format: date
             * @description Stichtag für Reduzierungen in diesem Jahr
             */
            reductionCutoff: string;
            premiumRate: components["schemas"]["PremiumRate"];
            formatVersion: string;
            /** Format: date */
            dueDate: string;
            creditor: components["schemas"]["MaskedCreditor"];
            debitCount: number;
            debitSum: string;
            listCount: number;
            listSum: string;
            /** @description enthaltene Mandate */
            archivedCount: number;
            /** @description Namen */
            changedNames: number;
            list: components["schemas"]["ContributionListEntry"][];
            /** @description sortiert nach Mandatsnummer, mit und ohne Lastschrift */
            raised: components["schemas"]["ContributionRaisedEntry"][];
            previousRuns: components["schemas"]["ContributionRun"][];
        };
        CreditorReview: {
            /** Format: int64 */
            creditorVersion: number;
        };
        FormatValidity: components["schemas"]["ContributionPeriod"] & {
            /** @enum {string} */
            code: "pain.008.001.02" | "pain.008.001.08";
        };
        ContributionSettings: {
            /** Format: int64 */
            version: number;
            creditor: {
                id: string;
                name: string;
                /** @description vollständig */
                iban: string;
                bic: string | null;
            } | null;
            /** @description MM-TT */
            fiscalYearStart: string;
            /** @description Vorlage mit {Wirtschaftsjahr} und {Mandatsnummer} */
            remittance: string;
            premiumRates: components["schemas"]["PremiumRate"][];
            formatVersions: components["schemas"]["FormatValidity"][];
            reductionCutoffs: components["schemas"]["ReductionCutoff"][];
            /** Format: date-time */
            lastChangedAt: string | null;
            lastChangedBy: string | null;
            creditorNotice: components["schemas"]["CreditorNotice"] | null;
        };
        ContributionSettingsChange: {
            /** Format: int64 */
            version: number;
            creditor: {
                id: string;
                name: string;
                iban: string;
                bic?: string | null;
            };
            fiscalYearStart: string;
            remittance: string;
            premiumRates: {
                perMille: string;
                validFrom: string;
                validUntil?: string | null;
                note?: string | null;
            }[];
            formatVersions: {
                code: string;
                validFrom: string;
                validUntil?: string | null;
            }[];
            reductionCutoffs: {
                month: number;
                /** @description null: letzter Tag des Monats */
                day?: number | null;
                validFrom: string;
                validUntil?: string | null;
                note?: string | null;
            }[];
            /**
             * @description Bestätigung nach 027 FR-023
             * @default false
             */
            confirmCollectedYears: boolean;
        };
        /** @description Stichtag für Reduzierungen (027 FR-006); gilt für Wirtschaftsjahre, die im Zeitraum beginnen */
        ReductionCutoff: {
            month: number;
            /** @description null: letzter Tag des Monats */
            day: number | null;
            /** Format: date */
            validFrom: string;
            /** Format: date */
            validUntil: string | null;
            note: string | null;
        };
        ContributionHistoryEntry: {
            /** Format: date-time */
            occurredAt: string;
            userName: string;
            changes: {
                /** @enum {string} */
                field: "CREDITOR" | "FISCAL_YEAR" | "REMITTANCE" | "PREMIUM_RATES" | "REDUCTION_CUTOFFS" | "FORMAT_VERSIONS";
                before: string | null;
                after: string | null;
            }[];
        };
        /** @description Bestätigung der Prüfung nach einer Änderung (Hinweis zu R-19) */
        OrganisationReview: {
            /** Format: int64 */
            version: number;
        };
        /** @description Eintrag des Änderungsverlaufs (006 data-model.md) */
        OrganisationHistoryEntry: {
            /** Format: date-time */
            occurredAt: string;
            /** @description Benutzerkennung */
            userName: string;
            /** @enum {string} */
            action: "CREATED" | "CHANGED";
            changes: {
                /** @enum {string} */
                field: "NAME" | "SHORT_NAME" | "ACCESS_CONTACT_LABEL" | "ACCESS_CONTACT_EMAIL" | "ACCESS_CONTACT_PHONE" | "VAT_RATES" | "CLEARANCE_LIMIT" | "HARVEST_CLEARANCE_RANGE" | "SINGLE_ITEM_RULES" | "HANDOVER_RULES" | "REVIEW_RULES" | "ACQUIRER_TERMINATION_RULES" | "FAQ" | "LICENCE_NUMBER" | "VERSION_VALID_FROM_MONTHS" | "TRACTOR_VALUE_LIMIT" | "LETTERHEAD" | "DOCUMENT_TEXTS" | "PROGRAM_LOGO" | "CERTIFICATE_LOGO" | "LOGO_MAX_BYTES" | "LEGACY_IMPORT" | "MAX_POSITIONS" | "FIRST_MANDATE_NUMBER";
                before?: string | null;
                after?: string | null;
            }[];
        };
        /** @description Aktueller Anmeldeschritt, Rollen, Fristen und Hinweis nach Entsperrung (001, 002, 003) */
        AuthState: {
            /** @enum {string} */
            step: "ANONYMOUS" | "PASSWORD_CHANGE" | "PASSKEY_ENROLLMENT" | "SECOND_FACTOR" | "REGISTRATION_PASSWORD" | "REGISTRATION_PASSKEY" | "RESET_PASSWORD" | "RESET_PASSKEY" | "AWAITING_APPROVAL" | "AUTHENTICATED";
            /** @description Nur in AWAITING_APPROVAL und AUTHENTICATED; sonst leer */
            roles?: ("TRUSTED_PERSON" | "ADMINISTRATOR" | "EXPORT" | "DIRECT_DEBIT" | "OFFICE_MANAGER" | "OFFICE_CLERK")[];
            username?: string;
            /**
             * Format: date-time
             * @description Nur in REGISTRATION_*
             */
            registrationExpiresAt?: string | null;
            /**
             * Format: date-time
             * @description Nur in RESET_* (003)
             */
            resetExpiresAt?: string | null;
            /** @description Einmaliger Hinweis nach Entsperrung, nur in AUTHENTICATED (003 FR-009) */
            notice?: {
                /** @enum {string} */
                kind: "UNLOCKED";
                /** Format: date-time */
                lockedAt: string;
                /** Format: date-time */
                unlockedAt: string;
            } | null;
            /** Format: date-time */
            reauthenticatedUntil?: string | null;
            /**
             * Format: date-time
             * @description Nur in AUTHENTICATED; Anmeldung plus 8 Stunden, harte Grenze (025 FR-013)
             */
            sessionEndsAt?: string | null;
            /** @description Nur in AUTHENTICATED; die vorige Anmeldung endete ohne Abmelden (025 FR-005) */
            previousSessionExpired?: boolean;
            previousLogin?: {
                /** Format: date-time */
                at?: string | null;
                failedAttemptsSince: number;
            } | null;
        };
        InvitationSummary: {
            /** Format: uuid */
            id: string;
            note: string;
            /** Format: date-time */
            createdAt: string;
            /** Format: date-time */
            expiresAt: string;
            /** @description Benutzerkennung des erzeugenden Administrators */
            createdBy: string;
        };
        AccountRoles: {
            /** Format: uuid */
            id: string;
            username: string;
            roles: ("TRUSTED_PERSON" | "ADMINISTRATOR" | "EXPORT" | "DIRECT_DEBIT" | "OFFICE_MANAGER" | "OFFICE_CLERK")[];
        };
        /** @description Ohne Vermerk und ohne handelnden Administrator (FR-020) */
        AccessHistory: {
            /** Format: date-time */
            lastResetAt?: string | null;
            lastLock?: {
                /** Format: date-time */
                lockedAt: string;
                /** Format: date-time */
                unlockedAt: string;
            } | null;
        };
        ManagedAccount: {
            /** Format: uuid */
            id: string;
            username: string;
            roles: ("TRUSTED_PERSON" | "ADMINISTRATOR" | "EXPORT" | "DIRECT_DEBIT" | "OFFICE_MANAGER" | "OFFICE_CLERK")[];
            /** @enum {string} */
            status: "ACTIVE" | "RESET_PENDING";
            locked: boolean;
            /** Format: date-time */
            lockedAt?: string | null;
            /** @description Benutzerkennung des Administrators oder 'Betreiber' */
            lockedBy?: string | null;
            /** @description Nur für Administratoren; nie für die betroffene Person */
            lockNote?: string | null;
            /** Format: date-time */
            resetCodeExpiresAt?: string | null;
            /** @description Name der Vertrauensperson, nur lesend; null, solange nicht gepflegt (023 FR-005) */
            contactName?: string | null;
            /** @description Telefon der Vertrauensperson, nur lesend; null, solange nicht gepflegt (023 FR-005) */
            contactPhone?: string | null;
        };
        /** @description Anschrift der Vertrauensperson; ganz oder gar nicht (023 FR-004) */
        TrustedPersonAddress: {
            street: string;
            houseNumber: string;
            postalCode: string;
            city: string;
        };
        /** @description Bankverbindung für die Einhebegebühr; Kontoinhaber und IBAN nur gemeinsam (023 FR-004) */
        TrustedPersonBankAccount: {
            accountHolder: string;
            /** @description Eingabe mit Leerzeichen in Vierergruppen erlaubt; gespeichert und ausgegeben ohne Leerzeichen */
            iban: string;
        };
        TrustedPersonDetails: {
            name: string | null;
            phone: string | null;
            mobile: string | null;
            email: string | null;
            address: components["schemas"]["TrustedPersonAddress"] | null;
            bankAccount: components["schemas"]["TrustedPersonBankAccount"] | null;
            /** @description Name und Telefon gespeichert (023 FR-002 */
            complete: boolean;
            /** Format: int64 */
            version: number;
            /** Format: date-time */
            updatedAt: string | null;
        };
        TrustedPersonDetailsInput: {
            name?: string | null;
            phone?: string | null;
            mobile?: string | null;
            email?: string | null;
            address?: components["schemas"]["TrustedPersonAddressInput"] | null;
            bankAccount?: components["schemas"]["TrustedPersonBankAccountInput"] | null;
            /**
             * Format: int64
             * @description Der gelesene Stand (023 FR-010)
             */
            version: number;
        };
        TrustedPersonAddressInput: {
            street?: string | null;
            houseNumber?: string | null;
            postalCode?: string | null;
            city?: string | null;
        };
        TrustedPersonBankAccountInput: {
            accountHolder?: string | null;
            iban?: string | null;
        };
        TrustedPersonDetailsHistory: {
            entries: components["schemas"]["TrustedPersonDetailsChange"][];
            /** @description Es gibt ältere Einträge */
            more: boolean;
        };
        TrustedPersonDetailsChange: {
            /** Format: date-time */
            occurredAt: string;
            /** @enum {string} */
            action: "CREATED" | "UPDATED";
            changes: {
                /** @enum {string} */
                field: "name" | "phone" | "mobile" | "email" | "address" | "bankAccount.accountHolder" | "bankAccount.iban";
                /** @description IBAN gekürzt (Länderkennung, …, letzte vier Stellen) */
                old: string | null;
                new: string | null;
            }[];
        };
        /**
         * @description Druckprofile oder PDF-Profile (036 FR-001)
         * @enum {string}
         */
        OutputKind: "PRINT" | "PDF";
        /**
         * @description Versicherungsschein, Inhalt (036 FR-006) oder eine Anlage (041 FR-001)
         * @enum {string}
         */
        OutputDocument: "CERTIFICATE" | "CONTENTS" | "PRODUCT_INFORMATION" | "CONSULTATION_RECORD" | "RECEIPT" | "PRIVACY_NOTICE" | "SEPA_MANDATE";
        OutputPart: {
            document: components["schemas"]["OutputDocument"];
            copies: number;
        };
        OutputProfile: {
            id: string;
            name: string;
            /** @description Vorgegeben: nur blankPages ist änderbar (036 FR-003) */
            predefined: boolean;
            /** @description Leerseiten für beidseitigen Druck (036 FR-011) */
            blankPages: boolean;
            parts: components["schemas"]["OutputPart"][];
        };
        OutputProfileList: {
            /** @description Favorit (Druck) oder Standard (PDF) */
            favouriteId: string;
            profiles: components["schemas"]["OutputProfile"][];
        };
        OutputProfiles: {
            /** Format: int64 */
            version: number;
            print: components["schemas"]["OutputProfileList"];
            pdf: components["schemas"]["OutputProfileList"];
        };
        OwnOutputProfileInput: {
            /** @description Leer für ein neues Profil */
            id?: string | null;
            name: string;
            blankPages: boolean;
            parts: components["schemas"]["OutputPart"][];
        };
        OutputProfileListInput: {
            favouriteId: string;
            /** @description Kennungen der vorgegebenen Profile mit Leerseiten */
            blankPages: string[];
            own: components["schemas"]["OwnOutputProfileInput"][];
        };
        OutputProfilesInput: {
            /**
             * Format: int64
             * @description Der gelesene Stand (036 FR-032)
             */
            version: number;
            print: components["schemas"]["OutputProfileListInput"];
            pdf: components["schemas"]["OutputProfileListInput"];
        };
        PendingAccount: {
            /** Format: uuid */
            id: string;
            username: string;
            /** Format: date-time */
            registeredAt: string;
            /**
             * Format: date-time
             * @description registeredAt + 30 Tage
             */
            decisionDeadline: string;
            invitationNote?: string | null;
        };
        /** @description 128 Bit Zufall, Base64url */
        RandomId: string;
        /** @description 128 Bit Zufall, Base32; Gruppierung nur in der Anzeige */
        RecoveryCodeValue: string;
        Problem: {
            status: number;
            code: string;
            correlationId?: string;
            mandateId?: components["schemas"]["RandomId"];
            errors?: {
                field: string;
                code: string;
            }[];
        };
        /** @enum {string} */
        MandateStatus: "ACTIVE" | "ARCHIVED";
        Termination: {
            /** @description Laufende Nummer der Kündigung im Mandat (030); früher begonnene stehen in pastTerminations */
            number: number;
            /**
             * Format: date
             * @description Fehlt bei NON_PAYMENT
             */
            receivedOn?: string | null;
            kind: components["schemas"]["TerminationKind"];
            /** Format: date */
            endsOn: string;
            /** @description Kündigungsschreiben (030 FR-010); null ohne Schreiben und immer bei NON_PAYMENT */
            letter?: components["schemas"]["Letter"] | null;
        } | null;
        /** @description Frühere Kündigung, zurückgenommen oder durch einen Ausschluss ersetzt (030 FR-004) */
        PastTermination: {
            number: number;
            kind: components["schemas"]["TerminationKind"];
            /** Format: date */
            receivedOn: string;
            /**
             * Format: date
             * @description Damaliges Vertragsende
             */
            endsOn: string;
            /** @description Kündigungsschreiben */
            letter?: components["schemas"]["Letter"] | null;
            /**
             * @description REVOKED zurückgenommen; EXCLUDED durch einen Ausschluss ersetzt (001 FR-069)
             * @enum {string}
             */
            end: "REVOKED" | "EXCLUDED";
            /**
             * Format: date
             * @description Eingang der Rücknahme; nur bei REVOKED
             */
            revokedOn?: string | null;
            /** @description Rücknahmeschreiben; nur bei REVOKED */
            revocationLetter?: components["schemas"]["Letter"] | null;
        };
        /** @description Angaben zu einem hinterlegten Schreiben, ohne Kennung und ohne ursprünglichen Dateinamen (030 FR-015) */
        Letter: {
            /** @enum {string} */
            mediaType: "application/pdf" | "image/jpeg";
            bytes: number;
            /** Format: date-time */
            storedAt: string;
            /**
             * Format: date-time
             * @description Nur bei einem am archivierten Mandat nachgereichten Schreiben
             */
            removableUntil?: string | null;
        };
        /**
         * @description Versicherungsschein, SEPA-Lastschriftmandat, Empfangsbestätigung, Beratungsprotokoll, Sonstiges (044 FR-001)
         * @enum {string}
         */
        SignedDocumentKind: "CERTIFICATE" | "SEPA_MANDATE" | "RECEIPT" | "CONSULTATION_RECORD" | "OTHER";
        SignedDocumentInput: {
            kind: components["schemas"]["SignedDocumentKind"];
            /** @description Abgeschlossene Version des Mandats; Pflicht bei CERTIFICATE (044 FR-003) */
            versionNumber?: number | null;
            /** @description Bezeichnung; Pflicht bei OTHER, sonst unzulässig (044 FR-002) */
            label?: string | null;
            /**
             * @description Bestätigung, nur am archivierten Mandat nötig (044 FR-021)
             * @default false
             */
            confirmed: boolean;
        };
        /** @description Angaben zu einem unterschriebenen Dokument, ohne ursprünglichen Dateinamen (044 FR-008) */
        SignedDocument: {
            id: string;
            kind: components["schemas"]["SignedDocumentKind"];
            versionNumber?: number | null;
            label?: string | null;
            /** @enum {string} */
            mediaType: "application/pdf" | "image/jpeg";
            bytes: number;
            /** Format: date-time */
            storedAt: string;
            /** @description Ob es sich jetzt entfernen lässt (044 FR-020 */
            removable: boolean;
            /**
             * Format: date-time
             * @description Ende der 24 Stunden eines am archivierten Mandat abgelegten Dokuments (044 FR-021)
             */
            removableUntil?: string | null;
        };
        SignedDocumentList: {
            /** @description Ob sich Dokumente ablegen lassen (044 FR-021) */
            addable: boolean;
            /** @description Abgeschlossene Versionen, neueste zuerst */
            versions: {
                number: number;
                /** Format: date */
                validFrom: string;
                /** @description Ob die Version aufgehoben ist (045 FR-014) */
                lifted: boolean;
            }[];
            documents: components["schemas"]["SignedDocument"][];
        };
        /**
         * @description ORDINARY regulär (FR-063); ACQUIRER_IMMEDIATE und ACQUIRER_YEAR_END außerordentlich durch den Erwerber nach einer Hofübergabe, zum Tag des Eingangs oder zum 31.12. seines Jahres (042 FR-011; 422 kind NO_FARM_TRANSFER ohne Hofübergabe als letztem Wechsel, receivedOn BEFORE_TRANSFER oder PERIOD_EXPIRED); NON_PAYMENT ist der Ausschluss und archiviert sofort (FR-069)
         * @enum {string}
         */
        TerminationKind: "ORDINARY" | "ACQUIRER_IMMEDIATE" | "ACQUIRER_YEAR_END" | "NON_PAYMENT";
        /**
         * @description FARM_TRANSFER Hofübergabe, INHERITANCE Erbfall (042 FR-001)
         * @enum {string}
         */
        PolicyholderChangeReason: "FARM_TRANSFER" | "INHERITANCE";
        PolicyholderChangeInput: {
            version: number;
            reason: components["schemas"]["PolicyholderChangeReason"];
            /**
             * Format: date
             * @description Tag des Übergangs: nicht in der Zukunft, nicht vor „gültig ab“ des Mandats oder dem vorigen Wechsel (042 FR-002)
             */
            effectiveOn: string;
            /**
             * Format: date
             * @description Tag, an dem der Erwerber von der Versicherung erfuhr; nur bei FARM_TRANSFER, vom Übergang bis heute
             */
            knownOn?: string | null;
            policyholder: components["schemas"]["NewMandateInput"]["policyholder"];
            address: components["schemas"]["NewMandateInput"]["address"];
            /** @description Neue Einzugsermächtigung; die des bisherigen geht nicht über (042 FR-005) */
            directDebit: boolean;
            bankAccount?: components["schemas"]["NewMandateInput"]["bankAccount"];
        };
        /** @description Wechsel des Versicherungsnehmers (042) */
        PolicyholderChange: {
            /** @description Version */
            versionNumber: number;
            reason: components["schemas"]["PolicyholderChangeReason"];
            /** Format: date */
            effectiveOn: string;
            /** Format: date */
            knownOn?: string | null;
            /** @description Ob die Version abgeschlossen ist; bis dahin gilt der bisherige */
            closed: boolean;
            /**
             * Format: date
             * @description Aushändigung an den neuen Versicherungsnehmer; gesetzt beim Abschluss, danach nur mit correctHandover änderbar
             */
            documentsHandedOverOn?: string | null;
            /** @description Name des bisherigen Versicherungsnehmers */
            previousPolicyholder: string;
            /** @description Ob eine Einzugsermächtigung des bisherigen gespeichert ist; sie lässt sich mit revokeDirectDebit widerrufen (042 FR-014) */
            previousDirectDebit: boolean;
        };
        /** @description Gründe für eine Überprüfung (040 FR-002, FR-003); null, wenn der Grund nicht zutrifft */
        SumReviewReasons: {
            /** @description Abgelaufene Frist in Jahren seit der letzten Überprüfung */
            overdueAfterYears: number | null;
            harvestValue: components["schemas"]["HarvestValueDeviation"] | null;
        };
        /** @description Abweichung des Erntewerts durch veränderte Getreidepreise (LfL-Preistelegramm, nur Orientierung; 040 FR-016) */
        HarvestValueDeviation: {
            /** @description Gerundet; positiv, wenn der Erntewert heute höher wäre */
            deviationPercent: number;
            /** @description Monat der Preise bei der letzten Überprüfung */
            pricesBefore: string;
            /** @description Monat der neuesten Preise */
            pricesNow: string;
        };
        SumReview: {
            due: boolean;
            /**
             * Format: date
             * @description Späterer Tag aus Abschluss der letzten Version und letzter Überprüfung ohne Änderung (Europe/Berlin); null ohne abgeschlossene Version
             */
            lastReviewedOn: string | null;
            /**
             * Format: date
             * @description Tag der letzten Überprüfung ohne Änderung, solange danach keine Version abgeschlossen wurde
             */
            deferredOn: string | null;
            /** @description Nummer der Version in Bearbeitung */
            openVersion: number | null;
            reasons: components["schemas"]["SumReviewReasons"];
            /** @description So viele Jahre ruht der Hinweis, wenn die Überprüfung heute ohne Änderung bestätigt wird */
            yearsAfterReview: number;
        };
        DueReviewCount: {
            dueItems: number;
        };
        DueReview: {
            mandateId: string;
            mandateNumber: number;
            policyholderName: string;
            /** Format: date */
            lastReviewedOn: string;
            /** @description Nummer der Version in Bearbeitung */
            openVersion: number | null;
            reasons: components["schemas"]["SumReviewReasons"];
        };
        DueReviewPage: {
            items: components["schemas"]["DueReview"][];
            page: number;
            size: number;
            /** @description Zahl aller fälligen Mandate */
            totalItems: number;
            /** @description Eigene Mandate */
            unreadableItems: number;
        };
        QueryText: {
            /** @description Ohne Leerraum am Rand; mehrzeilig */
            text: string;
        };
        /**
         * @description CLOSED: mit dem Erledigen der Meldung ohne Antwort geschlossen
         * @enum {string}
         */
        QueryStatus: "OPEN" | "ANSWERED" | "CLOSED";
        OpenQueries: {
            mandates: {
                mandateId: components["schemas"]["RandomId"];
                mandateNumber: number;
                policyholderName: string;
                /**
                 * Format: date-time
                 * @description Älteste offene Rückfrage
                 */
                askedAt: string;
            }[];
        };
        MandateQueries: {
            queries: {
                id: components["schemas"]["RandomId"];
                question: string;
                /** Format: date-time */
                askedAt: string;
                status: components["schemas"]["QueryStatus"];
                answer: string | null;
                /** Format: date-time */
                answeredAt: string | null;
            }[];
        };
        CertificateCheckRequest: {
            /** @description Mandatsnummer, Version und Signatur aus dem QR-Code */
            code: string;
        };
        /** @enum {string} */
        CertificateCheckOutcome: "GENUINE" | "NOT_GENUINE";
        CertificateCheck: {
            result: components["schemas"]["CertificateCheckOutcome"];
            /** @description Eckdaten der geprüften Version zum Vergleich mit dem Ausdruck; nur bei GENUINE */
            certificate: components["schemas"]["CheckedCertificate"] | null;
        };
        CheckedCertificate: {
            mandateNumber: number;
            versionNumber: number;
            policyholderName: string;
            totalSum: components["schemas"]["TotalAmount"];
            positionCount: number;
            /** Format: date */
            validFrom: string;
            /** Format: date-time */
            closedAt: string;
            /** @description Neueste geltende Version des Mandats; leer, wenn keine gilt */
            currentVersion: number | null;
            /**
             * Format: date-time
             * @description Aufhebung dieser Version (045)
             */
            liftedAt: string | null;
            /**
             * Format: date
             * @description Vertragsende einer geltenden Kündigung
             */
            contractEndsOn: string | null;
        };
        LegacyCertificateCheckRequest: {
            /** @description Gesamtsumme in ganzen Euro */
            totalSum: number;
            positionCount: number;
            code: string;
        };
        LegacyCertificateCheck: {
            result: components["schemas"]["CertificateCheckOutcome"];
        };
        /**
         * @description Wunsch des Mitglieds, Umzug des Mitglieds, Nachfolge, Ausfall der Vertrauensperson, anderer Grund
         * @enum {string}
         */
        TransferReason: "MEMBER_REQUEST" | "MEMBER_MOVED" | "SUCCESSION" | "ABSENCE" | "OTHER";
        /** @enum {string} */
        TransferStatus: "OPEN" | "ACCEPTED" | "REFUSED" | "WITHDRAWN";
        /**
         * @description OPEN_VERSION: offene Version; DRAFT: offener Entwurf; OFFERED: steht in einem offenen Angebot; NOT_AVAILABLE: bei der Annahme gelöscht, eingeschränkt oder nicht mehr bei der bisherigen Person
         * @enum {string}
         */
        TransferObstacle: "OPEN_VERSION" | "DRAFT" | "OFFERED" | "NOT_AVAILABLE";
        TransferOffer: {
            /**
             * Format: uuid
             * @description Die neue Vertrauensperson aus recipients
             */
            to: string;
            reason: components["schemas"]["TransferReason"];
            mandateIds: components["schemas"]["RandomId"][];
        };
        AbsenceTransferOffer: {
            /**
             * Format: uuid
             * @description Die gesperrte Person
             */
            from: string;
            /**
             * Format: uuid
             * @description Die neue Vertrauensperson aus recipients
             */
            to: string;
            reason: components["schemas"]["TransferReason"];
            mandateIds: components["schemas"]["RandomId"][];
        };
        MandateTransfer: {
            id: components["schemas"]["RandomId"];
            /**
             * @description Aus Sicht des angemeldeten Kontos
             * @enum {string}
             */
            direction: "INCOMING" | "OUTGOING";
            /** @description Name der bisherigen Vertrauensperson */
            from: string;
            /** @description Name der neuen Vertrauensperson */
            to: string;
            /** @description Nach Ausfall angeboten durch Geschäftsführer oder Administrator */
            byStaff: boolean;
            reason: components["schemas"]["TransferReason"];
            status: components["schemas"]["TransferStatus"];
            /** Format: date-time */
            offeredAt: string;
            /** Format: date-time */
            decidedAt: string | null;
            /** @description Alle angebotenen Mandate */
            mandateNumbers: number[];
            /** @description Bei ACCEPTED, was nicht übergegangen ist */
            keptBack: {
                number: number;
                obstacle: components["schemas"]["TransferObstacle"];
            }[];
        };
        AbsenceTransfer: {
            id: components["schemas"]["RandomId"];
            /** @description Name der bisherigen Vertrauensperson */
            from: string;
            /** @description Name der neuen Vertrauensperson */
            to: string;
            /** @description Nach Ausfall angeboten durch Geschäftsführer oder Administrator */
            byStaff: boolean;
            reason: components["schemas"]["TransferReason"];
            status: components["schemas"]["TransferStatus"];
            /** Format: date-time */
            offeredAt: string;
            /** Format: date-time */
            decidedAt: string | null;
            /** @description Alle angebotenen Mandate */
            mandateNumbers: number[];
            /** @description Bei ACCEPTED, was nicht übergegangen ist */
            keptBack: {
                number: number;
                obstacle: components["schemas"]["TransferObstacle"];
            }[];
        };
        MandateTransfers: {
            transfers: components["schemas"]["MandateTransfer"][];
        };
        TransferCount: {
            incoming: number;
        };
        TransferCandidates: {
            mandates: {
                id: components["schemas"]["RandomId"];
                number: number;
                /** @description null, wenn das Mandat nicht lesbar ist oder der Leser den Namen nicht sehen darf */
                policyholderName: string | null;
                /** @enum {string} */
                status: "RUNNING" | "TERMINATED" | "ARCHIVED";
                obstacles: components["schemas"]["TransferObstacle"][];
            }[];
            /** @description Freigeschaltete, nicht gesperrte Vertrauenspersonen mit Name und Telefon, nach Name */
            recipients: {
                /** Format: uuid */
                id: string;
                name: string;
                phone: string;
            }[];
        };
        AbsenceTransfers: {
            /** @description Gesperrte Konten mit mindestens einem Mandat, nach Name */
            persons: {
                /** Format: uuid */
                id: string;
                /** @description Name oder Benutzerkennung */
                name: string;
                mandateCount: number;
            }[];
            transfers: components["schemas"]["AbsenceTransfer"][];
        };
        OfficeNoticeTransfer: {
            /** @description Name oder Benutzerkennung der bisherigen Vertrauensperson */
            from: string;
            /** @description Name oder Benutzerkennung der neuen Vertrauensperson */
            to: string;
            reason: components["schemas"]["TransferReason"];
            /** @description Die übergegangenen Mandate */
            mandateNumbers: number[];
        };
        /**
         * @description Wartet auf die Geschäftsstelle, von ihr beantwortet oder endgültig abgeschlossen (050 FR-012, FR-013)
         * @enum {string}
         */
        QuestionStatus: "WAITING" | "ANSWERED" | "CLOSED";
        QuestionInput: {
            /** @description Ohne Leerraum am Rand; einzeilig */
            subject: string;
            /** @description Ohne Leerraum am Rand; mehrzeilig */
            text: string;
            /** @description Eigenes Mandat mit mindestens einer abgeschlossenen Version */
            mandateId?: components["schemas"]["RandomId"] | null;
        };
        QuestionEntryInput: {
            /** @description Ohne Leerraum am Rand; mehrzeilig */
            text: string;
            seenEntries: components["schemas"]["SeenEntries"];
        };
        QuestionClosingInput: {
            seenEntries: components["schemas"]["SeenEntries"];
        };
        /** @description Zahl der Beiträge, die die Person gesehen hat (050 FR-015) */
        SeenEntries: number;
        QuestionEntry: {
            /** @enum {string} */
            side: "TRUSTED_PERSON" | "OFFICE";
            /** @description Benutzerkennung, nur für die Geschäftsstelle und nur bei ihren Beiträgen; sonst null (050 FR-007, FR-016) */
            writtenBy: string | null;
            /** Format: date-time */
            writtenAt: string;
            /** @description null, wenn er sich nicht entschlüsseln lässt */
            text: string | null;
        };
        Question: {
            id: components["schemas"]["RandomId"];
            /** @description null, wenn er sich nicht entschlüsseln lässt */
            subject: string | null;
            /** @description Mandat, auf das sich die Frage bezieht */
            mandateNumber: number | null;
            status: components["schemas"]["QuestionStatus"];
            /** Format: date-time */
            askedAt: string;
            /**
             * Format: date-time
             * @description Seit wann der Stand gilt
             */
            since: string;
            /**
             * Format: date-time
             * @description Letzter Beitrag oder Abschluss
             */
            changedAt: string;
            /** @description Neues von der Geschäftsstelle, seit die Person die Frage zuletzt geöffnet hat (050 FR-014) */
            unread: boolean;
        };
        QuestionDetails: {
            question: components["schemas"]["Question"];
            entries: components["schemas"]["QuestionEntry"][];
        };
        QuestionPage: {
            items: components["schemas"]["Question"][];
            page: number;
            size: number;
            totalItems: number;
        };
        UnreadQuestionCount: {
            unread: number;
        };
        OfficeQuestion: {
            id: components["schemas"]["RandomId"];
            /** @description null, wenn er sich nicht entschlüsseln lässt */
            subject: string | null;
            /** @description Mandat, auf das sich die Frage bezieht */
            mandateNumber: number | null;
            status: components["schemas"]["QuestionStatus"];
            /** Format: date-time */
            askedAt: string;
            /**
             * Format: date-time
             * @description Seit wann der Stand gilt
             */
            since: string;
            /**
             * Format: date-time
             * @description Letzter Beitrag oder Abschluss
             */
            changedAt: string;
            /** @description Name der fragenden Vertrauensperson */
            trustedPerson: string;
        };
        OfficeQuestionDetails: {
            question: components["schemas"]["OfficeQuestion"];
            /** @description Telefonnummer der Vertrauensperson */
            phone: string | null;
            entries: components["schemas"]["QuestionEntry"][];
        };
        OfficeQuestionPage: {
            items: components["schemas"]["OfficeQuestion"][];
            page: number;
            size: number;
            totalItems: number;
        };
        WaitingQuestionCount: {
            waiting: number;
        };
        OfficeNoticeCount: {
            newItems: number;
        };
        /** @enum {string} */
        OfficeNoticeStatus: "NEW" | "SEEN" | "DONE";
        OfficeNoticeMark: {
            /** @description Benutzerkennung; null, wenn es das Konto nicht mehr gibt */
            by: string | null;
            /** Format: date-time */
            at: string;
        };
        OfficeNoticeProgress: {
            status: components["schemas"]["OfficeNoticeStatus"];
            /** @description Stand der letzten Rückfrage */
            query: components["schemas"]["QueryStatus"] | null;
            /** @description Wer die Meldung zuerst gesehen hat */
            seen: components["schemas"]["OfficeNoticeMark"] | null;
            /** @description Wer sie zuletzt erledigt hat; nur bei DONE */
            done: components["schemas"]["OfficeNoticeMark"] | null;
        };
        OfficeNotice: {
            id: components["schemas"]["RandomId"];
            /** @enum {string} */
            kind: "NEW_MANDATE" | "TAKEN_OVER" | "INCREASE" | "DECREASE" | "DATA_CHANGE" | "TERMINATED" | "TERMINATION_LIFTED" | "MANDATE_REMOVED" | "TRANSFERRED";
            /** Format: date-time */
            occurredAt: string;
            progress: components["schemas"]["OfficeNoticeProgress"];
            /**
             * @description UNAVAILABLE: gelöscht oder eingeschränkt (004); UNREADABLE: lässt sich nicht entschlüsseln
             * @enum {string}
             */
            mandateState: "AVAILABLE" | "UNAVAILABLE" | "UNREADABLE";
            /** @description Nur bei AVAILABLE und MANDATE_REMOVED */
            mandateNumber: number | null;
            /** @description Laut gemeldeter Version; nur bei AVAILABLE */
            policyholderName: string | null;
            /** @description Name oder Benutzerkennung; nur bei AVAILABLE */
            trustedPerson: string | null;
            /** @description Gesamtsumme der gemeldeten Version; nur bei AVAILABLE */
            totalSum: string | null;
            /** @description Nur bei TRANSFERRED (049); mandateState ist dann UNAVAILABLE, weil die Meldung kein einzelnes Mandat zeigt */
            transfer: components["schemas"]["OfficeNoticeTransfer"] | null;
        };
        OfficeNoticePage: {
            items: components["schemas"]["OfficeNotice"][];
            page: number;
            size: number;
            totalItems: number;
        };
        OfficeNoticeVersion: {
            number: number;
            /** Format: date */
            validFrom: string;
            /** @description null bei Version 1 */
            totalSumBefore: string | null;
            totalSumAfter: components["schemas"]["TotalAmount"];
            /** @description Geänderte Versicherungssummen gegenüber der Vorgängerversion; bei Version 1 alle Summen über 0 */
            sums: {
                /** @enum {string} */
                field: "harvestValue" | "deadStock" | "deadStockCommercial" | "deadStockSingleItems" | "livestock" | "householdContents" | "precautionaryCover" | "fireBrigadeCosts" | "clearanceAndSalvageCosts";
                before: string | null;
                after: string;
            }[];
            positions: {
                added: number;
                changed: number;
                removed: number;
            };
            /** @description Wechsel des Versicherungsnehmers mit dieser Version (042) */
            policyholderChanged: boolean;
            /**
             * Format: date-time
             * @description Wann die Version über 0,00 € mit ihrer Kündigung aufgehoben wurde (045); null, wenn sie gilt
             */
            liftedAt: string | null;
        };
        OfficeNoticeTermination: {
            kind: components["schemas"]["TerminationKind"];
            /** Format: date */
            receivedOn: string | null;
            /** Format: date */
            endsOn: string;
        };
        OfficeNoticeQuery: {
            question: string;
            /** @description Benutzerkennung; null, wenn es das Konto nicht mehr gibt */
            askedBy: string | null;
            /** Format: date-time */
            askedAt: string;
            status: components["schemas"]["QueryStatus"];
            answer: string | null;
            /** Format: date-time */
            answeredAt: string | null;
        };
        OfficeNoticeDetails: {
            notice: components["schemas"]["OfficeNotice"];
            version: components["schemas"]["OfficeNoticeVersion"] | null;
            /** @description Ob es zur Version einen gespeicherten Versicherungsschein gibt */
            certificate: boolean;
            /** @description Zur Version abgelegte unterschriebene Versicherungsscheine (044), neueste zuerst */
            signedCertificates: {
                id: string;
                /** @enum {string} */
                mediaType: "application/pdf" | "image/jpeg";
                bytes: number;
                /** Format: date-time */
                storedAt: string;
            }[];
            /** @description Heute geltende Kündigung oder Ausschluss */
            termination: components["schemas"]["OfficeNoticeTermination"] | null;
            queries: components["schemas"]["OfficeNoticeQuery"][];
        };
        HandoverCorrectionRange: {
            /**
             * Format: date
             * @description Frühester erlaubter Tag, eingeschlossen
             */
            earliest: string;
            /**
             * Format: date
             * @description Spätester erlaubter Tag, eingeschlossen: der Tag des Abschlusses der Version
             */
            latest: string;
            /**
             * Format: date
             * @description Heutiger Tag in Europe/Berlin
             */
            today: string;
            /** @description Tage nach der Aushändigung, in denen sich ein Widerspruch erfassen lässt (001 FR-068) */
            objectionPeriodDays: number;
        };
        TerminationPreview: {
            /** Format: date */
            endsOn: string;
            archivesImmediately: boolean;
        };
        Amount: string;
        TotalAmount: string;
        Phone: string | null;
        /** Format: email */
        Email: string | null;
        ShortText: string;
        Note: string | null;
        /** @description Alle erfassten Angaben; anders als bei der Anlage sind die Versicherungssummen Pflicht (033 FR-002) */
        MandateInput: WithRequired<components["schemas"]["NewMandateInput"], "insuredSums">;
        /** @description Angaben bei der Anlage; ohne insuredSums stehen alle Summen auf 0.00 (033 FR-002) */
        NewMandateInput: {
            /**
             * @description Firma, Person oder beides (028 FR-022). Fehlercodes: REQUIRED an company und lastName ohne
             *     jede Angabe, REQUIRED an lastName bei einem Vornamen ohne Nachnamen, TOO_LONG an company
             *     (ohne Firma an lastName), wenn „Firma, Vorname Nachname“ länger als 200 Zeichen ist.
             */
            policyholder: {
                company?: string | null;
                /** @description Nur zusammen mit lastName */
                firstName?: string | null;
                /** @description Pflicht ohne Firma */
                lastName?: string | null;
                contact?: {
                    phone?: components["schemas"]["Phone"];
                    mobile?: components["schemas"]["Phone"];
                    email?: components["schemas"]["Email"];
                } | null;
            };
            address: {
                street: components["schemas"]["ShortText"];
                houseNumber: string;
                postalCode: string;
                city: components["schemas"]["ShortText"];
            };
            /** @description Einzugsermächtigung */
            directDebit: boolean;
            /** @description Pflicht genau bei directDebit = true, sonst unzulässig (FR-070) */
            bankAccount?: {
                accountHolder: components["schemas"]["ShortText"];
                /**
                 * @description IBAN eines SEPA-Landes, vollständig geprüft (007 data-model: Prüfung). Fehlercodes:
                 *     INVALID_CHARACTERS, COUNTRY_NOT_ALLOWED, INVALID_LENGTH, INVALID_STRUCTURE,
                 *     INVALID_CHECKSUM. Antworten enthalten den Wert nie.
                 */
                iban: string;
            } | null;
            /** Format: date */
            validFrom: string;
            /** Format: date */
            memberSince?: string | null;
            publicNote?: components["schemas"]["Note"];
            internalNote?: components["schemas"]["Note"];
            vatDeductible?: boolean | null;
            /** @description Versicherungsbetrieb ist gewerblich (019 FR-003); fehlt oder null = Nein */
            commercialOperation?: boolean | null;
            /**
             * @description harvestValue, deadStock, deadStockCommercial, deadStockSingleItems, livestock und
             *     householdContents ergeben sich immer aus Betrag × Anzahl der Positionen ihrer Summe, ohne
             *     Positionen 0.00 (017 FR-001). In der Eingabe müssen sie genau diesen Wert haben, beim
             *     Anlegen also 0.00 (017 FR-002). Von Hand erfasst werden nur
             *     precautionaryCover, fireBrigadeCosts und clearanceAndSalvageCosts.
             */
            insuredSums?: {
                harvestValue: components["schemas"]["Amount"];
                deadStock: components["schemas"]["Amount"];
                deadStockCommercial: components["schemas"]["Amount"];
                deadStockSingleItems: components["schemas"]["Amount"];
                livestock: components["schemas"]["Amount"];
                householdContents: components["schemas"]["Amount"];
                precautionaryCover: components["schemas"]["Amount"];
                fireBrigadeCosts: components["schemas"]["Amount"];
                clearanceAndSalvageCosts: components["schemas"]["Amount"];
            };
        };
        Mandate: {
            id: components["schemas"]["RandomId"];
            mandateNumber: number;
            status: components["schemas"]["MandateStatus"];
            termination?: components["schemas"]["Termination"];
            /** @description Frühere Kündigungen mit ihrem Ende, die älteste zuerst (030 FR-004). Für Status, Beitrag und Fristen zählt nur termination. */
            pastTerminations: components["schemas"]["PastTermination"][];
            /** @description Gesetzt, wenn sich die letzte Rücknahme als irrtümlich erfasst aufheben lässt (030 FR-008) */
            revocationUndo?: {
                /** @description Das Mandat wird damit sofort archiviert */
                archivesImmediately: boolean;
                /** @description Fehlt, wenn die Rücknahme keine 0-€-Version aufgehoben hat (045 FR-016, FR-017) */
                zeroVersion?: {
                    number: number;
                    /** Format: date */
                    validFrom: string;
                    /** @description true, wenn sie wieder gilt; false, wenn es schon eine spätere oder offene Version gibt und sie aufgehoben bleibt */
                    appliesAgain: boolean;
                };
            } | null;
            /** @description Fehlt, wenn das Mandat nicht auf 0,00 € gesetzt ist (045 FR-007) */
            zeroVersion?: components["schemas"]["ZeroVersion"];
            /** @description Ob sich fehlende Schreiben ergänzen lassen: bis zur Archivierung, danach bis 31.12. X+3 (030 FR-013, FR-014) */
            lettersAddable: boolean;
            /**
             * Format: date-time
             * @description Gesetzt
             */
            deletableUntil?: string | null;
            /**
             * Format: date
             * @description Letzter Tag für die Erfassung eines Widerspruchs
             */
            objectionPossibleUntil?: string | null;
            /**
             * Format: date
             * @description Aushändigung von Versicherungsschein und Satzung; gesetzt beim Abschluss von Version 1 (033 FR-006), danach nur mit correctHandover änderbar (039)
             */
            documentsHandedOverOn?: string | null;
            /** @description Wechsel des Versicherungsnehmers, der älteste zuerst (042) */
            policyholderChanges: components["schemas"]["PolicyholderChange"][];
            /**
             * Format: date
             * @description Letzter Tag für den Eingang einer außerordentlichen Kündigung des Erwerbers; fehlt, wenn der letzte Wechsel keine Hofübergabe ist (042 FR-011)
             */
            acquirerTerminationUntil?: string | null;
            /** @description true, wenn die nicht pflichtigen Angaben nach Ablauf der Frist gelöscht sind (004 FR-003); diese Felder fehlen dann */
            retentionReduced?: boolean;
            version: number;
            /** @description Die Summen 1 bis 4 gespeicherter Mandate werden beim Lesen aus den Positionen berechnet; totalSumNew und totalSumPrevious folgen nach 001 FR-019 (017 FR-006) */
            content: components["schemas"]["MandateInput"];
            totalSumNew: components["schemas"]["TotalAmount"];
            totalSumPrevious: components["schemas"]["TotalAmount"];
            /** @description Bank der deutschen IBAN aus dem Verzeichnis in Gebrauch, je Antwort ermittelt und nie gespeichert (007 FR-008); null ohne IBAN, bei ausländischer IBAN oder unbekannter Bankleitzahl */
            bank?: components["schemas"]["Bank"] | null;
            /** @description Positionen in Anzeigereihenfolge (010 FR-006): mit Sortierreihenfolge aufsteigend, dann nach Titel. Die Versicherungssummen 1 bis 4 sind die Summe von Betrag × Anzahl ihrer Positionen, ohne Positionen 0,00 (017 FR-001). */
            positions?: components["schemas"]["Position"][];
            /** @description Gruppen in Anzeigereihenfolge. Unter householdContents je Gebäude in der Reihenfolge der Gebäude erst die Räume in ihrer Reihenfolge (016 FR-006b), dann HOUSEHOLD_MISC und HOUSEHOLD_NON_OWNER; unter anderen Summen mit Sortierreihenfolge aufsteigend, dann nach Bezeichnung (015 FR-005). Höchstens 50 Gruppen ohne Standardgruppen. Zwischensummen sind reine Anzeige. */
            positionGroups?: components["schemas"]["PositionGroup"][];
            /** @description Gebäude unter 4. Häusliches Inventar in ihrer Reihenfolge (016 FR-006a); das erste ist das erste Gebäude. Immer mindestens eines. */
            buildings?: components["schemas"]["Building"][];
            /** @description Abschreibungspläne der Einzelstücke und Werte zum heutigen Tag (019 FR-010, FR-013); fehlt ohne Plan. Berechnet, nie gespeichert; ändert weder Summen noch Gesamtsummen. */
            depreciation?: components["schemas"]["Depreciation"];
            /** @description Version des Versicherungsscheins in Bearbeitung (020 FR-001, FR-012); fehlt ohne offene Version. Der Inhalt des Mandats ist dann der Entwurf; wirksam ist die letzte abgeschlossene Version (FR-018). */
            openVersion?: components["schemas"]["OpenVersion"];
            /** @description Letzte abgeschlossene Version (020 FR-012), nie eine aufgehobene (045 FR-014); fehlt, solange Version 1 offen ist. Liegt validFrom in der Zukunft, gilt bis dahin die vorige Version. */
            lastVersion?: components["schemas"]["LastVersion"];
            /** @description Nur bei offener Version: Briefkopf des Versicherungsscheins ohne Pflichtangaben (Anschrift und Telefon der Geschäftsstelle, Geschäftsführer, 1. Vorsitzender, Bankverbindung des Vereins; 021 FR-011); die Version lässt sich dann nicht abschließen (FR-021) */
            letterheadIncomplete?: boolean;
        };
        OpenVersion: {
            number: number;
            /** Format: date-time */
            startedAt: string;
            /** @description Nur true oder fehlend: Version 1 eines aus dem Altsystem übernommenen Mandats (024). Der Abschluss verlangt keine Aushändigung und nimmt keine an (033 FR-013). */
            takenOver?: boolean;
            /** @description Netto-Änderungen gegen den Stand zu Beginn der Version, Vorschau der Zusammenfassung (020 FR-007, FR-011) */
            preview?: components["schemas"]["VersionSummary"];
        };
        LastVersion: {
            number: number;
            /** Format: date */
            validFrom: string;
            /** Format: date-time */
            closedAt: string;
            kind: components["schemas"]["VersionKind"];
        };
        /**
         * @description Art der Version, abgeleitet aus der Gesamtsumme gegen die Vorversion (020 FR-009): NEW Neuaufnahme, INCREASE Erhöhung, DECREASE Reduzierung, DATA_CHANGE Datenänderung
         * @enum {string}
         */
        VersionKind: "NEW" | "INCREASE" | "DECREASE" | "DATA_CHANGE";
        /** @description Zusammenfassung einer Version (020 FR-011): netto gegen den Stand zu Beginn der Version */
        VersionSummary: {
            positions: components["schemas"]["VersionItemChange"][];
            groups: components["schemas"]["VersionNamedChange"][];
            buildings: components["schemas"]["VersionNamedChange"][];
            /** @description Einzelwerte 5 bis 7, vatDeductible, commercialOperation, policyholder.company, policyholder.firstName, policyholder.lastName, publicNote; bei einem Wechsel des Versicherungsnehmers policyholderChange.reason, policyholderChange.effectiveOn und policyholderChange.knownOn (042 FR-007) */
            values: components["schemas"]["VersionFieldChange"][];
            totals: {
                before: components["schemas"]["TotalAmount"];
                after: components["schemas"]["TotalAmount"];
            };
        };
        VersionItemChange: {
            id: string;
            /** @enum {string} */
            change: "ADDED" | "CHANGED" | "REMOVED";
            title: string;
            /** @description Geänderte Felder mit alt und neu; bei neuen und entfernten Positionen alle Felder. group ist die Bezeichnung der Gruppe. */
            fields: components["schemas"]["VersionFieldChange"][];
        };
        VersionNamedChange: {
            id: string;
            /** @enum {string} */
            change: "ADDED" | "RENAMED" | "REMOVED";
            name: string;
            before?: string | null;
            after?: string | null;
        };
        VersionFieldChange: {
            field: string;
            before?: string | null;
            after?: string | null;
        };
        VersionListEntry: {
            number: number;
            /**
             * @description LIFTED: aufgehoben, zählt für keinen Tag mehr (045 FR-014)
             * @enum {string}
             */
            status: "CLOSED" | "LIFTED";
            /**
             * Format: date-time
             * @description Nur bei LIFTED
             */
            liftedAt?: string;
            /**
             * @description Nur bei LIFTED: Rücknahme der Kündigung oder Kündigung irrtümlich erfasst
             * @enum {string}
             */
            liftedReason?: "REVOKED" | "RECORDED_IN_ERROR";
            /** Format: date-time */
            startedAt: string;
            /** Format: date-time */
            closedAt: string;
            /** Format: date */
            validFrom: string;
            kind: components["schemas"]["VersionKind"];
            totalSumNew: components["schemas"]["TotalAmount"];
            totalSumPrevious: components["schemas"]["TotalAmount"];
            summary: components["schemas"]["VersionSummary"];
        };
        VersionList: {
            items: components["schemas"]["VersionListEntry"][];
        };
        /** @description Stand einer abgeschlossenen Version mit den Stammdaten zum Abschluss (020 FR-004, FR-012); nur lesbar */
        VersionState: {
            /** @description Für die Überschrift der Vorschau (032 FR-004) */
            mandateNumber: number;
            version: components["schemas"]["VersionListEntry"];
            content: components["schemas"]["MandateInput"];
            positions: components["schemas"]["Position"][];
            positionGroups: components["schemas"]["PositionGroup"][];
            buildings: components["schemas"]["Building"][];
            depreciation?: components["schemas"]["Depreciation"] | null;
        };
        ContributionFloors: {
            floors: components["schemas"]["ContributionFloor"][];
        };
        /** @description Stand am Stichtag eines Wirtschaftsjahres (027 FR-013) */
        ContributionFloor: {
            /** @description z. B. 2026 oder 2026/27 */
            fiscalYear: string;
            /** Format: date */
            start: string;
            /** Format: date */
            end: string;
            /** Format: date */
            reductionCutoff: string;
            /** @description Gesamtsumme der abgeschlossenen Version, die am Stichtag gilt; null, wenn dort keine gilt */
            sumAtCutoff: string | null;
        };
        ZeroVersionInput: {
            version: number;
            /**
             * @description Ausdrückliche Bestätigung nach Nachfrage mit Folgen
             * @constant
             */
            confirmed: true;
            /**
             * Format: date
             * @description Ab wann kein Versicherungsschutz mehr besteht, von earliest bis latest
             */
            validFrom: string;
        };
        ZeroVersionOptions: {
            /**
             * Format: date
             * @description Heute oder „gültig ab“ der vorigen Version, der spätere Tag
             */
            earliest: string;
            /**
             * Format: date
             * @description Vertragsende oder heute plus versionValidFromMonths Monate, der frühere Tag
             */
            latest: string;
            /** @description Je Wirtschaftsjahr mit Stichtag, in das „gültig ab“ fallen kann, ältestes zuerst */
            floors: components["schemas"]["ContributionFloor"][];
        };
        /** @description Version, mit der das gekündigte Mandat auf 0,00 € gesetzt ist, und die Version, die nach einer Rücknahme wieder gilt (045) */
        ZeroVersion: {
            number: number;
            /** Format: date */
            validFrom: string;
            previousNumber: number;
            /** Format: date */
            previousValidFrom: string;
        };
        VersionHistory: {
            items: {
                /** @enum {string} */
                kind: "POSITION" | "GROUP" | "BUILDING";
                id: string;
                /** @description Zuletzt bekannte Bezeichnung */
                name: string;
                events: {
                    versionNumber: number;
                    /** Format: date-time */
                    closedAt: string;
                    /** @enum {string} */
                    change: "ADDED" | "CHANGED" | "RENAMED" | "REMOVED";
                }[];
            }[];
        };
        Depreciation: {
            /** @description Summe 2c und Vorsorge zum heutigen Tag (Europe/Berlin) */
            today: {
                /** Format: date */
                date: string;
                deadStockSingleItems: components["schemas"]["TotalAmount"];
                precautionaryCover: components["schemas"]["TotalAmount"];
            };
            plans: components["schemas"]["DepreciationPlan"][];
        };
        DepreciationPlan: {
            positionId: components["schemas"]["RandomId"];
            /** Format: date */
            firstDepreciationOn: string;
            rules: components["schemas"]["SingleItemRules"];
            rows: components["schemas"]["DepreciationRow"][];
        };
        DepreciationRow: {
            /**
             * Format: date
             * @description Stichtag 1. Januar
             */
            from: string;
            amount: components["schemas"]["TotalAmount"];
            /** @description auf die Untergrenze gekappt */
            capped: boolean;
            insuredSum: components["schemas"]["TotalAmount"];
            precautionaryTotal: components["schemas"]["TotalAmount"];
        };
        /**
         * @description Art einer Gruppe (015 FR-002): Räume nur unter householdContents, Ställe nur unter deadStock, GENERAL unter jeder Summe mit Positionen. HOUSEHOLD_MISC („Sonstiges häusliches Inventar“) und HOUSEHOLD_NON_OWNER („Nicht Hauseigent. o. häusliches Inventar“) sind die Standardgruppen jedes Gebäudes (016 FR-001); nur der Server legt sie an
         * @enum {string}
         */
        GroupKind: "LIVING_ROOM" | "DINING_ROOM" | "KITCHEN" | "BEDROOM" | "CHILDRENS_ROOM" | "YOUTH_ROOM" | "GUEST_ROOM" | "SEWING_ROOM" | "BATHROOM" | "HALLWAY" | "STUDY" | "CELLAR" | "ATTIC" | "GARAGE" | "OTHER_ROOM" | "CATTLE_STABLE" | "PIG_STABLE" | "OTHER_STABLE" | "GENERAL" | "HOUSEHOLD_MISC" | "HOUSEHOLD_NON_OWNER";
        /** @description Eingabe einer Gruppe (015 FR-002); Fehlerpfade relativ zur Gruppe */
        PositionGroupInput: {
            /**
             * @description Einzelwerte (precautionaryCover, fireBrigadeCosts, clearanceAndSalvageCosts): 422 GROUPS_NOT_ALLOWED
             * @enum {string|null}
             */
            insuredSum?: "harvestValue" | "deadStock" | "deadStockCommercial" | "deadStockSingleItems" | "livestock" | "householdContents" | "precautionaryCover" | "fireBrigadeCosts" | "clearanceAndSalvageCosts" | null;
            /**
             * @description Muss zur Summe passen, sonst 422 KIND_NOT_ALLOWED; HOUSEHOLD_MISC und HOUSEHOLD_NON_OWNER immer 422 KIND_NOT_ALLOWED (nur der Server legt Standardgruppen an)
             * @enum {string|null}
             */
            kind?: "LIVING_ROOM" | "DINING_ROOM" | "KITCHEN" | "BEDROOM" | "CHILDRENS_ROOM" | "YOUTH_ROOM" | "GUEST_ROOM" | "SEWING_ROOM" | "BATHROOM" | "HALLWAY" | "STUDY" | "CELLAR" | "ATTIC" | "GARAGE" | "OTHER_ROOM" | "CATTLE_STABLE" | "PIG_STABLE" | "OTHER_STABLE" | "GENERAL" | "HOUSEHOLD_MISC" | "HOUSEHOLD_NON_OWNER" | null;
            name?: string | null;
            /** @description Ganze Zahl 0 bis 9999; unter householdContents nicht erlaubt (422 NOT_ALLOWED), dort gilt die Reihenfolge per Drag & Drop (016 FR-006b) */
            sortOrder?: string | null;
            /** @description Gebäude des Raums (016 FR-007); Pflicht unter householdContents (422 REQUIRED), sonst nicht erlaubt (422 NOT_ALLOWED); unbekanntes Gebäude: 422 UNKNOWN_BUILDING */
            buildingId?: string | null;
        };
        PositionGroup: {
            id: components["schemas"]["RandomId"];
            insuredSum: string;
            kind: components["schemas"]["GroupKind"];
            name: string;
            sortOrder?: string | null;
            /** @description Gebäude; unter householdContents immer gesetzt, sonst null (016) */
            buildingId?: string | null;
        };
        /** @description Eingabe eines Gebäudes (016 FR-006); Fehlerpfade relativ zum Gebäude */
        BuildingInput: {
            name?: string | null;
        };
        Building: {
            id: components["schemas"]["RandomId"];
            name: string;
        };
        /** @description Neue Gliederung unter householdContents (016 FR-006a, FR-006b): alle Gebäude in neuer Reihenfolge, je Gebäude alle seine Räume in neuer Reihenfolge, ohne Standardgruppen */
        HouseholdOrderInput: {
            buildings: {
                buildingId: components["schemas"]["RandomId"];
                roomIds: components["schemas"]["RandomId"][];
            }[];
        };
        /** @description Eingabe einer Position (010 FR-002, FR-011; 011 FR-002, FR-020); Fehlerpfade relativ zur Position, z. B. title, vehicle.vin oder measure.unit */
        PositionInput: {
            /**
             * @description HARVEST genau unter harvestValue (014 FR-001): neue Positionen anderer Art unter harvestValue 422 KIND_NOT_ALLOWED an kind; HARVEST unter anderer Summe 422 KIND_NOT_ALLOWED an insuredSum
             * @enum {string|null}
             */
            kind?: "GENERAL" | "VEHICLE" | "MACHINE" | "HARVEST" | null;
            /**
             * @description precautionaryCover, fireBrigadeCosts und clearanceAndSalvageCosts sind Einzelwerte ohne Positionen (012 FR-005): 422 SINGLE_VALUE am Feld insuredSum, beim Anlegen und Ändern
             * @enum {string|null}
             */
            insuredSum?: "harvestValue" | "deadStock" | "deadStockCommercial" | "deadStockSingleItems" | "livestock" | "householdContents" | "precautionaryCover" | "fireBrigadeCosts" | "clearanceAndSalvageCosts" | null;
            title?: string | null;
            /** @description Betrag je Stück wie Amount; bei HARVEST mit berechneter Fruchtart ignoriert, der Server rechnet (014 FR-005); berechnet über 999999999.99: 422 TOO_LARGE */
            amount?: string | null;
            /** @description Ganze Zahl 1 bis 9999; fehlt = 1; bei HARVEST nur 1 */
            quantity?: string | null;
            /** @description Ganze Zahl 0 bis 9999 */
            sortOrder?: string | null;
            description?: string | null;
            internalNote?: string | null;
            /** @description Für den Versicherungsnehmer bestimmt */
            publicNote?: string | null;
            vehicle?: components["schemas"]["VehicleInput"] | null;
            machine?: components["schemas"]["MachineInput"] | null;
            measure?: components["schemas"]["MeasureInput"] | null;
            harvest?: components["schemas"]["HarvestInput"] | null;
            singleItem?: components["schemas"]["SingleItemInput"] | null;
            /** @description Gruppe derselben Summe (015 FR-003); fehlt oder gehört zu anderer Summe: 422 GROUP_NOT_IN_SUM. Unter householdContents ohne Angabe: Sonstiges häusliches Inventar des ersten Gebäudes (016 FR-004) */
            groupId?: string | null;
            /** @description Vorlage, aus der die Position entsteht (037 FR-008, FR-009). Anlegen: falsche Form 422 FORMAT, unbekannt 422 UNKNOWN; zurückgezogene werden angenommen. Ändern: fehlt sie, bleibt die gespeicherte; eine andere 422 NOT_ALLOWED */
            templateId?: string | null;
            /** @description Position für alle Vertrauenspersonen vorschlagen (048 FR-001). 422 NOT_ALLOWED bei einer Position mit Vorlage; 409 ALREADY_PROPOSED oder ALREADY_ASSIGNED */
            proposeTemplate?: boolean | null;
        };
        /** @description Vorlage und Vorschlag einer Position (048); templateId fehlt bei einer freien */
        PositionTemplateState: {
            templateId?: components["schemas"]["RandomId"];
            /** @description Es gibt einen offenen Vorschlag zu dieser Position */
            proposed: boolean;
        };
        /** @description Eigener Vorschlag (048 data-model.md) */
        OwnProposal: {
            id: components["schemas"]["RandomId"];
            /** @enum {string} */
            insuredSum: "harvestValue" | "deadStock" | "deadStockCommercial" | "deadStockSingleItems" | "livestock" | "householdContents";
            /** @enum {string} */
            group?: "LIVING_ROOM" | "DINING_ROOM" | "KITCHEN" | "BEDROOM" | "CHILDRENS_ROOM" | "YOUTH_ROOM" | "GUEST_ROOM" | "SEWING_ROOM" | "BATHROOM" | "HALLWAY" | "STUDY" | "CELLAR" | "ATTIC" | "GARAGE" | "OTHER_ROOM" | "CATTLE_STABLE" | "PIG_STABLE" | "OTHER_STABLE" | "GENERAL" | "HOUSEHOLD_MISC" | "HOUSEHOLD_NON_OWNER";
            title: string;
            /** @enum {string} */
            kind: "GENERAL" | "VEHICLE" | "MACHINE" | "HARVEST";
            /** @enum {string} */
            machineType?: "SOIL_AND_CROP_CARE" | "HARVESTER" | "COMBINE_HARVESTER" | "LOADING_AND_TRANSPORT" | "INDOOR_AND_INSTALLATIONS" | "WORKSHOP" | "OTHER";
            /** @enum {string} */
            vehicleType?: "CAR" | "TRUCK" | "TRACTOR" | "TRAILER" | "SELF_PROPELLED_MACHINE" | "MOTORCYCLE" | "OTHER";
            cropType?: components["schemas"]["HarvestCropType"];
            /** @enum {string} */
            measureUnit?: "TONNE" | "QUINTAL" | "KILOGRAM" | "CUBIC_METRE" | "LITRE" | "SQUARE_METRE" | "METRE" | "KILOWATT";
            /** @enum {string} */
            status: "OPEN" | "ACCEPTED" | "MERGED" | "REJECTED";
            /** Format: date-time */
            proposedAt: string;
            /** Format: date-time */
            decidedAt?: string;
            /** @description Heutiger Titel der Vorlage bei ACCEPTED und MERGED */
            templateTitle?: string;
            /** @description Begründung bei REJECTED */
            reason?: string;
        };
        OwnProposals: {
            proposals: components["schemas"]["OwnProposal"][];
        };
        UnseenProposalCount: {
            /** Format: int64 */
            unseen: number;
        };
        OpenProposalCount: {
            /** Format: int64 */
            open: number;
        };
        /** @description Vorschlag für die Entscheidenden (048) */
        OfficeProposal: {
            id: components["schemas"]["RandomId"];
            /** @enum {string} */
            insuredSum: "harvestValue" | "deadStock" | "deadStockCommercial" | "deadStockSingleItems" | "livestock" | "householdContents";
            /** @enum {string} */
            group?: "LIVING_ROOM" | "DINING_ROOM" | "KITCHEN" | "BEDROOM" | "CHILDRENS_ROOM" | "YOUTH_ROOM" | "GUEST_ROOM" | "SEWING_ROOM" | "BATHROOM" | "HALLWAY" | "STUDY" | "CELLAR" | "ATTIC" | "GARAGE" | "OTHER_ROOM" | "CATTLE_STABLE" | "PIG_STABLE" | "OTHER_STABLE" | "GENERAL" | "HOUSEHOLD_MISC" | "HOUSEHOLD_NON_OWNER";
            title: string;
            /** @enum {string} */
            kind: "GENERAL" | "VEHICLE" | "MACHINE" | "HARVEST";
            /** @enum {string} */
            machineType?: "SOIL_AND_CROP_CARE" | "HARVESTER" | "COMBINE_HARVESTER" | "LOADING_AND_TRANSPORT" | "INDOOR_AND_INSTALLATIONS" | "WORKSHOP" | "OTHER";
            /** @enum {string} */
            vehicleType?: "CAR" | "TRUCK" | "TRACTOR" | "TRAILER" | "SELF_PROPELLED_MACHINE" | "MOTORCYCLE" | "OTHER";
            cropType?: components["schemas"]["HarvestCropType"];
            /** @enum {string} */
            measureUnit?: "TONNE" | "QUINTAL" | "KILOGRAM" | "CUBIC_METRE" | "LITRE" | "SQUARE_METRE" | "METRE" | "KILOWATT";
            /** @enum {string} */
            status: "OPEN" | "ACCEPTED" | "MERGED" | "REJECTED";
            /** Format: date-time */
            proposedAt: string;
            /** Format: date-time */
            decidedAt?: string;
            /** @description Heutiger Titel der Vorlage bei ACCEPTED und MERGED */
            templateTitle?: string;
            /** @description Begründung bei REJECTED */
            reason?: string;
            /** @description Name der Vertrauensperson; ersatzweise die Benutzerkennung */
            proposedBy: string;
            /** @description Benutzerkennung der entscheidenden Person */
            decidedBy?: string;
        };
        ProposalPage: {
            items: components["schemas"]["OfficeProposal"][];
            page: number;
            pageSize: number;
            /** Format: int64 */
            totalItems: number;
        };
        ProposalMerge: {
            templateId: components["schemas"]["RandomId"];
        };
        ProposalRejection: {
            reason: string;
        };
        /** @description Verweist auf eine Zeile der Auswertung (048) */
        OtherPositionsRowKey: {
            /** @enum {string} */
            insuredSum: "harvestValue" | "deadStock" | "deadStockCommercial" | "deadStockSingleItems" | "livestock" | "householdContents";
            /** @enum {string} */
            group?: "LIVING_ROOM" | "DINING_ROOM" | "KITCHEN" | "BEDROOM" | "CHILDRENS_ROOM" | "YOUTH_ROOM" | "GUEST_ROOM" | "SEWING_ROOM" | "BATHROOM" | "HALLWAY" | "STUDY" | "CELLAR" | "ATTIC" | "GARAGE" | "OTHER_ROOM" | "CATTLE_STABLE" | "PIG_STABLE" | "OTHER_STABLE" | "GENERAL" | "HOUSEHOLD_MISC" | "HOUSEHOLD_NON_OWNER";
            /** @description Vereinheitlichte Bezeichnung aus der Auswertung */
            key: string;
        };
        /** @description Gleiche Bezeichnungen einer Summe und Gruppe (048 FR-014, FR-015) */
        OtherPositionsRow: {
            /** @enum {string} */
            insuredSum: "harvestValue" | "deadStock" | "deadStockCommercial" | "deadStockSingleItems" | "livestock" | "householdContents";
            /** @enum {string} */
            group?: "LIVING_ROOM" | "DINING_ROOM" | "KITCHEN" | "BEDROOM" | "CHILDRENS_ROOM" | "YOUTH_ROOM" | "GUEST_ROOM" | "SEWING_ROOM" | "BATHROOM" | "HALLWAY" | "STUDY" | "CELLAR" | "ATTIC" | "GARAGE" | "OTHER_ROOM" | "CATTLE_STABLE" | "PIG_STABLE" | "OTHER_STABLE" | "GENERAL" | "HOUSEHOLD_MISC" | "HOUSEHOLD_NON_OWNER";
            /** @description Vereinheitlichte Bezeichnung aus der Auswertung */
            key: string;
            /** @description Häufigste Schreibweise */
            title: string;
            count: number;
            total: components["schemas"]["Amount"];
            smallest: components["schemas"]["Amount"];
            largest: components["schemas"]["Amount"];
            /** @description Zeilen mit derselben Zahl sind einander ähnlich */
            cluster?: number;
            templateId?: components["schemas"]["RandomId"];
            /** @description Nur bei zugeordneten */
            templateTitle?: string;
        };
        OtherPositions: {
            rows: components["schemas"]["OtherPositionsRow"][];
            totalRows: number;
            /** @description Ausgewertete Mandate */
            mandates: number;
            /** @description Mandate */
            unreadable: number;
        };
        OtherPositionsAssignment: {
            rows: components["schemas"]["OtherPositionsRowKey"][];
            templateId?: components["schemas"]["RandomId"];
            template?: components["schemas"]["PositionTemplateInput"];
        };
        OtherPositionsAssigned: {
            assigned: number;
        };
        AssignmentRemoval: {
            row: components["schemas"]["OtherPositionsRowKey"];
            templateId: components["schemas"]["RandomId"];
        };
        AssignmentsRemoved: {
            removed: number;
        };
        /** @description Vorlage für eine Position (037 data-model.md); fehlende Merkmale entfallen */
        PositionTemplate: {
            id: components["schemas"]["RandomId"];
            /** @enum {string} */
            insuredSum: "harvestValue" | "deadStock" | "deadStockCommercial" | "deadStockSingleItems" | "livestock" | "householdContents";
            /** @enum {string} */
            group?: "LIVING_ROOM" | "DINING_ROOM" | "KITCHEN" | "BEDROOM" | "CHILDRENS_ROOM" | "YOUTH_ROOM" | "GUEST_ROOM" | "SEWING_ROOM" | "BATHROOM" | "HALLWAY" | "STUDY" | "CELLAR" | "ATTIC" | "GARAGE" | "OTHER_ROOM" | "CATTLE_STABLE" | "PIG_STABLE" | "OTHER_STABLE" | "GENERAL" | "HOUSEHOLD_MISC" | "HOUSEHOLD_NON_OWNER";
            title: string;
            /** @enum {string} */
            kind: "GENERAL" | "VEHICLE" | "MACHINE" | "HARVEST";
            /** @enum {string} */
            machineType?: "SOIL_AND_CROP_CARE" | "HARVESTER" | "COMBINE_HARVESTER" | "LOADING_AND_TRANSPORT" | "INDOOR_AND_INSTALLATIONS" | "WORKSHOP" | "OTHER";
            /** @enum {string} */
            vehicleType?: "CAR" | "TRUCK" | "TRACTOR" | "TRAILER" | "SELF_PROPELLED_MACHINE" | "MOTORCYCLE" | "OTHER";
            cropType?: components["schemas"]["HarvestCropType"];
            /** @enum {string} */
            measureUnit?: "TONNE" | "QUINTAL" | "KILOGRAM" | "CUBIC_METRE" | "LITRE" | "SQUARE_METRE" | "METRE" | "KILOWATT";
            /** @description false: zurückgezogen, steht nicht zur Auswahl */
            active: boolean;
        };
        PositionTemplates: {
            templates: components["schemas"]["PositionTemplate"][];
        };
        /** @description Vorlage in der Verwaltung (037) */
        AdminPositionTemplate: {
            id: components["schemas"]["RandomId"];
            /** @enum {string} */
            insuredSum: "harvestValue" | "deadStock" | "deadStockCommercial" | "deadStockSingleItems" | "livestock" | "householdContents";
            /** @enum {string} */
            group?: "LIVING_ROOM" | "DINING_ROOM" | "KITCHEN" | "BEDROOM" | "CHILDRENS_ROOM" | "YOUTH_ROOM" | "GUEST_ROOM" | "SEWING_ROOM" | "BATHROOM" | "HALLWAY" | "STUDY" | "CELLAR" | "ATTIC" | "GARAGE" | "OTHER_ROOM" | "CATTLE_STABLE" | "PIG_STABLE" | "OTHER_STABLE" | "GENERAL" | "HOUSEHOLD_MISC" | "HOUSEHOLD_NON_OWNER";
            title: string;
            /** @enum {string} */
            kind: "GENERAL" | "VEHICLE" | "MACHINE" | "HARVEST";
            /** @enum {string} */
            machineType?: "SOIL_AND_CROP_CARE" | "HARVESTER" | "COMBINE_HARVESTER" | "LOADING_AND_TRANSPORT" | "INDOOR_AND_INSTALLATIONS" | "WORKSHOP" | "OTHER";
            /** @enum {string} */
            vehicleType?: "CAR" | "TRUCK" | "TRACTOR" | "TRAILER" | "SELF_PROPELLED_MACHINE" | "MOTORCYCLE" | "OTHER";
            cropType?: components["schemas"]["HarvestCropType"];
            /** @enum {string} */
            measureUnit?: "TONNE" | "QUINTAL" | "KILOGRAM" | "CUBIC_METRE" | "LITRE" | "SQUARE_METRE" | "METRE" | "KILOWATT";
            /** @description false: zurückgezogen, steht nicht zur Auswahl */
            active: boolean;
            /** Format: int64 */
            version: number;
            /** Format: date-time */
            updatedAt: string;
        };
        AdminPositionTemplates: {
            templates: components["schemas"]["AdminPositionTemplate"][];
            /** @description Keine Vorlage des Altsystems fehlt */
            legacyListComplete: boolean;
        };
        PositionTemplateInput: {
            /** @enum {string|null} */
            insuredSum?: "harvestValue" | "deadStock" | "deadStockCommercial" | "deadStockSingleItems" | "livestock" | "householdContents" | null;
            /**
             * @description Raum, Stall oder Standardgruppe; muss zur Summe passen; leer = ganze Summe
             * @enum {string|null}
             */
            group?: "LIVING_ROOM" | "DINING_ROOM" | "KITCHEN" | "BEDROOM" | "CHILDRENS_ROOM" | "YOUTH_ROOM" | "GUEST_ROOM" | "SEWING_ROOM" | "BATHROOM" | "HALLWAY" | "STUDY" | "CELLAR" | "ATTIC" | "GARAGE" | "OTHER_ROOM" | "CATTLE_STABLE" | "PIG_STABLE" | "OTHER_STABLE" | "GENERAL" | "HOUSEHOLD_MISC" | "HOUSEHOLD_NON_OWNER" | null;
            title?: string | null;
            /**
             * @description HARVEST genau unter harvestValue
             * @enum {string|null}
             */
            kind?: "GENERAL" | "VEHICLE" | "MACHINE" | "HARVEST" | null;
            /**
             * @description Nur bei MACHINE
             * @enum {string|null}
             */
            machineType?: "SOIL_AND_CROP_CARE" | "HARVESTER" | "COMBINE_HARVESTER" | "LOADING_AND_TRANSPORT" | "INDOOR_AND_INSTALLATIONS" | "WORKSHOP" | "OTHER" | null;
            /**
             * @description Nur bei VEHICLE
             * @enum {string|null}
             */
            vehicleType?: "CAR" | "TRUCK" | "TRACTOR" | "TRAILER" | "SELF_PROPELLED_MACHINE" | "MOTORCYCLE" | "OTHER" | null;
            /**
             * @description Pflicht bei HARVEST
             * @enum {string|null}
             */
            cropType?: "GRAIN" | "STRAW" | "FORAGE" | "ROOT_CROPS" | "SPECIAL_CROP" | "PURCHASED_FEED" | "SILAGE_MAIZE" | "OLD_HARVEST_STOCKS" | "CLEARANCE_WORK" | null;
            /**
             * @description Nur bei GENERAL und MACHINE
             * @enum {string|null}
             */
            measureUnit?: "TONNE" | "QUINTAL" | "KILOGRAM" | "CUBIC_METRE" | "LITRE" | "SQUARE_METRE" | "METRE" | "KILOWATT" | null;
        };
        PositionTemplateChange: {
            /** @enum {string|null} */
            insuredSum?: "harvestValue" | "deadStock" | "deadStockCommercial" | "deadStockSingleItems" | "livestock" | "householdContents" | null;
            /**
             * @description Raum, Stall oder Standardgruppe; muss zur Summe passen; leer = ganze Summe
             * @enum {string|null}
             */
            group?: "LIVING_ROOM" | "DINING_ROOM" | "KITCHEN" | "BEDROOM" | "CHILDRENS_ROOM" | "YOUTH_ROOM" | "GUEST_ROOM" | "SEWING_ROOM" | "BATHROOM" | "HALLWAY" | "STUDY" | "CELLAR" | "ATTIC" | "GARAGE" | "OTHER_ROOM" | "CATTLE_STABLE" | "PIG_STABLE" | "OTHER_STABLE" | "GENERAL" | "HOUSEHOLD_MISC" | "HOUSEHOLD_NON_OWNER" | null;
            title?: string | null;
            /**
             * @description HARVEST genau unter harvestValue
             * @enum {string|null}
             */
            kind?: "GENERAL" | "VEHICLE" | "MACHINE" | "HARVEST" | null;
            /**
             * @description Nur bei MACHINE
             * @enum {string|null}
             */
            machineType?: "SOIL_AND_CROP_CARE" | "HARVESTER" | "COMBINE_HARVESTER" | "LOADING_AND_TRANSPORT" | "INDOOR_AND_INSTALLATIONS" | "WORKSHOP" | "OTHER" | null;
            /**
             * @description Nur bei VEHICLE
             * @enum {string|null}
             */
            vehicleType?: "CAR" | "TRUCK" | "TRACTOR" | "TRAILER" | "SELF_PROPELLED_MACHINE" | "MOTORCYCLE" | "OTHER" | null;
            /**
             * @description Pflicht bei HARVEST
             * @enum {string|null}
             */
            cropType?: "GRAIN" | "STRAW" | "FORAGE" | "ROOT_CROPS" | "SPECIAL_CROP" | "PURCHASED_FEED" | "SILAGE_MAIZE" | "OLD_HARVEST_STOCKS" | "CLEARANCE_WORK" | null;
            /**
             * @description Nur bei GENERAL und MACHINE
             * @enum {string|null}
             */
            measureUnit?: "TONNE" | "QUINTAL" | "KILOGRAM" | "CUBIC_METRE" | "LITRE" | "SQUARE_METRE" | "METRE" | "KILOWATT" | null;
            /** Format: int64 */
            version: number;
        };
        PositionTemplateVersion: {
            /** Format: int64 */
            version: number;
        };
        /** @description Eintrag des Änderungsverlaufs (037 data-model.md) */
        PositionTemplateHistoryEntry: {
            /** Format: date-time */
            occurredAt: string;
            /** @description Benutzerkennung */
            userName: string;
            /** @enum {string} */
            action: "CREATED" | "CHANGED" | "WITHDRAWN" | "RESTORED" | "LEGACY_LIST_ADOPTED" | "PROPOSAL_ACCEPTED" | "PROPOSAL_MERGED" | "PROPOSAL_REJECTED" | "POSITIONS_ASSIGNED" | "ASSIGNMENTS_REMOVED";
            /** @description Titel nach der Änderung; fehlt bei LEGACY_LIST_ADOPTED und PROPOSAL_REJECTED */
            title?: string;
            /** @description Zahl der neuen Vorlagen bei LEGACY_LIST_ADOPTED, der Positionen bei POSITIONS_ASSIGNED und ASSIGNMENTS_REMOVED (048) */
            count?: number;
            changes: {
                /** @enum {string} */
                field: "insuredSum" | "group" | "title" | "kind" | "machineType" | "vehicleType" | "cropType" | "measureUnit";
                before?: string | null;
                after?: string | null;
            }[];
        };
        /**
         * @description Fruchtart (014 FR-002)
         * @enum {string}
         */
        HarvestCropType: "GRAIN" | "STRAW" | "FORAGE" | "ROOT_CROPS" | "SPECIAL_CROP" | "PURCHASED_FEED" | "SILAGE_MAIZE" | "OLD_HARVEST_STOCKS" | "CLEARANCE_WORK";
        /**
         * @description Erntewert-Angaben, genau bei kind HARVEST (014 FR-003). Pflicht und erlaubt je Fruchtart:
         *     GRAIN, STRAW, FORAGE, ROOT_CROPS: area, yieldPerHectare, price; SPECIAL_CROP: dazu yieldUnit
         *     (Titel Pflicht); PURCHASED_FEED (dt), SILAGE_MAIZE (m³): quantity, price; OLD_HARVEST_STOCKS,
         *     CLEARANCE_WORK: keine (Betrag als amount). Andere Angaben: 422 NOT_ALLOWED am Feld.
         */
        HarvestInput: {
            /** @enum {string|null} */
            cropType?: "GRAIN" | "STRAW" | "FORAGE" | "ROOT_CROPS" | "SPECIAL_CROP" | "PURCHASED_FEED" | "SILAGE_MAIZE" | "OLD_HARVEST_STOCKS" | "CLEARANCE_WORK" | null;
            /** @description Fläche in ha; ≥ 0, ≤ 99999999.99, höchstens zwei Nachkommastellen */
            area?: string | null;
            /** @description Ertrag je ha; Regel wie area */
            yieldPerHectare?: string | null;
            /** @enum {string|null} */
            yieldUnit?: "QUINTAL" | "KILOGRAM" | "TONNE" | "LITRE" | "PIECE" | null;
            /** @description Menge in dt bzw. m³; Regel wie area */
            quantity?: string | null;
            /** @description € je Einheit; Regel wie area; bei optierenden Mandaten ohne Umsatzsteuer */
            price?: string | null;
        };
        Harvest: {
            cropType: components["schemas"]["HarvestCropType"];
            area?: string | null;
            yieldPerHectare?: string | null;
            /** @enum {string|null} */
            yieldUnit?: "QUINTAL" | "KILOGRAM" | "TONNE" | "LITRE" | "PIECE" | null;
            quantity?: string | null;
            price?: string | null;
            /** @description Nur bei berechneten Erntewerten optierender Mandate: Wert vor der Aufrundung auf volle 50 € (014 FR-011) */
            unroundedAmount?: components["schemas"]["TotalAmount"] | null;
        };
        /**
         * @description Einzelstück über der Wertgrenze (019 FR-001 bis FR-007): genau bei deadStock,
         *     deadStockCommercial und deadStockSingleItems mit Betrag je Stück über der heute gültigen
         *     Wertgrenze Pflicht, sonst 422 NOT_ALLOWED an singleItem (fehlt es dort: REQUIRED).
         *     firstDepreciationOn Pflicht genau unter deadStockSingleItems (REQUIRED), ein 1. Januar
         *     (sonst NOT_JANUARY_FIRST) von 1900 bis laufendes Jahr + 1 (sonst DATE_RANGE), unter
         *     deadStock/deadStockCommercial NOT_ALLOWED. Unter deadStockSingleItems ist quantity 1
         *     (SINGLE_ITEM_QUANTITY an quantity). model, yearOfManufacture, registrationPlate und
         *     serialNumber nur bei kind GENERAL (sonst NOT_ALLOWED; Kfz und Maschine nutzen vehicle bzw.
         *     machine); Formate wie VehicleInput/MachineInput (FORMAT, RANGE, LENGTH,
         *     INVALID_CHARACTERS). acquiredOn ab 1900, nicht in der Zukunft (FORMAT, DATE_RANGE); price
         *     wie Amount, größer 0 (FORMAT, RANGE). Die Wertgrenze kommt aus den Einstellungen
         *     (getSingleItemRules), nicht aus dem Code.
         */
        SingleItemInput: {
            /** @description Mehr als der Anteil aus den Regeln außerhalb des Versicherungsbetriebs eingesetzt; Pflicht */
            mostlyUsedOutside?: boolean | null;
            /** @description Gehört zu einer fremdarbeitenden Bruchteilsgemeinschaft; Pflicht */
            contractingCommunity?: boolean | null;
            /**
             * Format: date
             * @description Erste Abschreibung zum
             */
            firstDepreciationOn?: string | null;
            /**
             * Format: date
             * @description Anschaffungsdatum, nicht in der Zukunft
             */
            acquiredOn?: string | null;
            /** @description Preis wie Amount, größer 0; bei optierenden Mandaten ohne Umsatzsteuer (018) */
            price?: string | null;
            /** @description Bauart/Typ */
            model?: string | null;
            /** @description Baujahr, ganze Zahl von 1900 bis zum laufenden Jahr */
            yearOfManufacture?: string | null;
            /** @description Polizeiliches Kennzeichen wie VehicleInput */
            registrationPlate?: string | null;
            /** @description Maschinen- bzw. Fahrgestellnummer wie MachineInput */
            serialNumber?: string | null;
        };
        SingleItem: {
            mostlyUsedOutside: boolean;
            contractingCommunity: boolean;
            /** Format: date */
            firstDepreciationOn?: string | null;
            /** Format: date */
            acquiredOn?: string | null;
            price?: components["schemas"]["TotalAmount"] | null;
            model?: string | null;
            yearOfManufacture?: string | null;
            registrationPlate?: string | null;
            serialNumber?: string | null;
        };
        /** @description Fahrzeugangaben, nur bei kind VEHICLE; Kennzeichen oder FIN ist Pflicht */
        VehicleInput: {
            registrationPlate?: string | null;
            manufacturer?: string | null;
            model?: string | null;
            /** @enum {string|null} */
            vehicleType?: "CAR" | "TRUCK" | "TRACTOR" | "TRAILER" | "SELF_PROPELLED_MACHINE" | "MOTORCYCLE" | "OTHER" | null;
            /** Format: date */
            firstRegistration?: string | null;
            vin?: string | null;
        };
        /** @description Maschinenangaben, nur bei kind MACHINE (011 FR-002); Fabrikat ist Pflicht */
        MachineInput: {
            manufacturer?: string | null;
            model?: string | null;
            /** @description Fahrgestell- oder Seriennummer; Buchstaben, Ziffern, - / . und Leerzeichen; gespeichert in Großbuchstaben */
            serialNumber?: string | null;
            /** @description Baujahr, ganze Zahl von 1900 bis zum laufenden Jahr */
            yearOfManufacture?: string | null;
            /** @description Ausführung */
            variant?: string | null;
            /** @enum {string|null} */
            machineType?: "SOIL_AND_CROP_CARE" | "HARVESTER" | "COMBINE_HARVESTER" | "LOADING_AND_TRANSPORT" | "INDOOR_AND_INSTALLATIONS" | "WORKSHOP" | "OTHER" | null;
        };
        /** @description Menge mit Einheit, nur bei kind GENERAL und MACHINE (011 FR-020 bis FR-023); beide oder keines. Ändert weder Betrag noch Summe. */
        MeasureInput: {
            /** @description Größer 0, höchstens 999999999, höchstens drei Nachkommastellen; Antwort ohne nachgestellte Nullen */
            value?: string | null;
            /** @enum {string|null} */
            unit?: "TONNE" | "QUINTAL" | "KILOGRAM" | "CUBIC_METRE" | "LITRE" | "SQUARE_METRE" | "METRE" | "KILOWATT" | null;
        };
        Position: {
            id: components["schemas"]["RandomId"];
            /** @enum {string} */
            kind: "GENERAL" | "VEHICLE" | "MACHINE" | "HARVEST";
            insuredSum: string;
            title: string;
            amount: components["schemas"]["TotalAmount"];
            quantity: string;
            value: components["schemas"]["TotalAmount"];
            sortOrder?: string | null;
            description?: string | null;
            internalNote?: string | null;
            publicNote?: string | null;
            hasPhoto: boolean;
            vehicle?: components["schemas"]["VehicleInput"] | null;
            machine?: components["schemas"]["MachineInput"] | null;
            measure?: components["schemas"]["MeasureInput"] | null;
            harvest?: components["schemas"]["Harvest"] | null;
            singleItem?: components["schemas"]["SingleItem"] | null;
            /** @description Gruppe der Position; unter householdContents immer gesetzt (016 FR-004) */
            groupId?: string | null;
            /** @description Aus dem Altsystem übernommen und seitdem nicht gespeichert (024 FR-008); hindert den Abschluss nicht */
            importReview?: boolean;
            /** @description Vorlage, aus der die Position entstand (037 FR-009); ändert sich nie */
            templateId?: string | null;
        };
        Bank: {
            name: string;
            place: string;
            bic: string | null;
        };
        BankDirectory: {
            /** Format: date */
            validFrom: string;
            /** Format: date */
            validUntil: string;
            /** @description Schlüssel ist die Bankleitzahl (8 Ziffern) */
            banks: {
                [key: string]: components["schemas"]["Bank"];
            };
        };
        BankDirectoryNotices: {
            notices: components["schemas"]["BankDirectoryNotice"][];
        };
        /** @description Hinweis auf eine auffällige Änderung des Verzeichnisses (007 FR-017, R-20) */
        BankDirectoryNotice: {
            id: string;
            /** @enum {string} */
            kind: "CHANGED" | "REJECTED";
            /** Format: date-time */
            createdAt: string;
            /** Format: date-time */
            lastOccurredAt: string;
            occurrences: number;
            /**
             * @description nur bei REJECTED
             * @enum {string|null}
             */
            reason: "PAGE_CHANGED" | "TOO_LARGE" | "INVALID_FILE" | "TOO_FEW_BANKS" | "TOO_MANY_REMOVED" | "UNUSUAL_VALIDITY_START" | "UNUSUAL_VALIDITY_LENGTH" | "OLDER_THAN_IN_USE" | null;
            /**
             * Format: date
             * @description nur bei CHANGED
             */
            validFrom: string | null;
            /**
             * Format: date
             * @description nur bei CHANGED
             */
            validUntil: string | null;
            /** @description nur bei CHANGED */
            changedCount: number | null;
            /** @description bei CHANGED die ersten 20 Änderungen nach Bankleitzahl, sonst leer */
            changes: components["schemas"]["BankDirectoryChange"][];
        };
        BankDirectoryChange: {
            bankCode: string;
            /** @enum {string} */
            field: "NAME" | "PLACE" | "BIC";
            before: string;
            after: string;
        };
        /** @description Bestätigung bis einschließlich dieses Hinweises */
        BankDirectoryNoticeReview: {
            upTo: string;
        };
        MandateSummary: {
            id: components["schemas"]["RandomId"];
            mandateNumber: number;
            policyholderName: string;
            postalCode: string;
            city: string;
            /** Format: date */
            validFrom: string;
            /** @description Gesamte Versicherungssumme neu, Stand der Mandatsseite */
            totalSum: components["schemas"]["TotalAmount"];
            /** @description true, wenn dieser Stand eine offene Version ist (028 FR-010) */
            draft: boolean;
            /**
             * Format: date-time
             * @description Letzte Änderung
             */
            updatedAt: string;
            status: components["schemas"]["MandateStatus"];
            /** Format: date */
            terminationEndsOn?: string | null;
            terminationKind?: components["schemas"]["TerminationKind"] | null;
        };
        PositionSearchRequest: {
            /** @description Suchbegriff, gezählt ohne äußere Leerzeichen; mindestens ein Buchstabe oder eine Ziffer */
            query: string;
            /** @description Suche nur in diesem Mandat */
            mandateId?: components["schemas"]["RandomId"] | null;
            /** @description Nur mit mandateId: abgeschlossene Version; fehlt sie, gilt der Stand der Mandatsseite */
            versionNumber?: number | null;
            /** @description Auch archivierte Mandate; nur ohne mandateId */
            includeArchived?: boolean | null;
            /** @description Auch ältere abgeschlossene Versionen */
            includeEarlierVersions?: boolean | null;
        };
        PositionSearchResult: {
            /** @description Anzahl aller gefundenen Treffer */
            total: number;
            /** @description false, wenn nicht alle Mandate durchsucht werden konnten (026 FR-013) */
            complete: boolean;
            hits: components["schemas"]["PositionSearchHit"][];
        };
        PositionSearchHit: {
            mandateId: components["schemas"]["RandomId"];
            mandateNumber: number;
            /** @description Name in der gefundenen Fassung */
            policyholderName: string;
            archived: boolean;
            terminationKind?: components["schemas"]["TerminationKind"] | null;
            /** Format: date */
            terminationEndsOn?: string | null;
            /** @description Version, die der Treffer öffnet; null: Mandatsseite */
            versionNumber?: number | null;
            positionId: components["schemas"]["RandomId"];
            title: string;
            amount: components["schemas"]["TotalAmount"];
            quantity: string;
            insuredSum: string;
            groupName?: string | null;
            buildingName?: string | null;
            matches: components["schemas"]["PositionMatch"][];
            state: components["schemas"]["PositionHitState"];
            stateVersion?: number | null;
            /** Format: date */
            stateDate?: string | null;
        };
        PositionMatch: {
            /** @description Feld der Position, z. B. vehicle.registrationPlate; nie der Titel */
            field: string;
            /** @description Wert oder Ausschnitt, höchstens 160 Zeichen; bei internalNote immer null (026 FR-009) */
            text?: string | null;
        };
        /**
         * @description Abweichung vom heute gültigen Stand (026 FR-010, data-model.md Kennzeichnung)
         * @enum {string}
         */
        PositionHitState: "CURRENT" | "DRAFT_ADDED" | "DRAFT_CHANGED" | "DRAFT_REMOVED" | "VALID_FROM" | "ENDS_ON" | "CHANGES_ON" | "NO_LONGER_INSURED" | "EARLIER_VERSION";
        /**
         * @description Laufende (auch gekündigte), nur gekündigte, archivierte oder alle (028 FR-005)
         * @enum {string}
         */
        ListedStatus: "RUNNING" | "TERMINATED" | "ARCHIVED" | "ALL";
        /**
         * @description Spalte der Sortierung (028 FR-011)
         * @enum {string}
         */
        MandateListSort: "MANDATE_NUMBER" | "POLICYHOLDER" | "CITY" | "VALID_FROM" | "TOTAL_SUM" | "UPDATED_AT" | "STATUS";
        MandateListRequest: {
            /** @description Begriff, gezählt ohne äußere Leerzeichen; mindestens ein Buchstabe oder eine Ziffer; ohne Angabe kein Filter */
            query?: string | null;
            /** @description Vorgabe RUNNING */
            status?: components["schemas"]["ListedStatus"];
            /** @description Vorgabe MANDATE_NUMBER */
            sort?: components["schemas"]["MandateListSort"];
            /**
             * @description Vorgabe ASC
             * @enum {string}
             */
            direction?: "ASC" | "DESC";
            /** @description Vorgabe 0 */
            page?: number;
            /** @description Vorgabe 50 */
            size?: number;
        };
        MandatePage: {
            items: components["schemas"]["MandateSummary"][];
            page: number;
            size: number;
            /** @description Anzahl der passenden Mandate */
            totalItems: number;
            /** @description Anzahl aller eigenen Mandate des Status, auch nicht lesbarer (028 FR-006) */
            totalInStatus: number;
            /** @description Anzahl nicht lesbarer Mandate des Status (028 FR-014) */
            unreadableItems: number;
        };
        HoldInput: {
            /** @enum {string} */
            scope: "INSTANCE" | "MANDATE";
            /** @description Pflicht bei MANDATE, verboten bei INSTANCE */
            mandateNumber?: number;
            /** @enum {string} */
            reasonKind: "TAX_AUDIT" | "CLAIM" | "OTHER_LEGAL";
            note: string;
        };
        Hold: {
            /** @description INSTANCE oder M-<Mandatsnummer> */
            id: string;
            /** @enum {string} */
            scope: "INSTANCE" | "MANDATE";
            mandateNumber?: number;
            /** @enum {string} */
            reasonKind: "TAX_AUDIT" | "CLAIM" | "OTHER_LEGAL";
            note: string;
            /** @description Benutzerkennung des setzenden Administrators */
            setBy: string;
            /** Format: date-time */
            setAt: string;
            liftRequestedBy?: string;
            /** Format: date-time */
            liftRequestedAt?: string;
            /**
             * Format: date-time
             * @description frühestens wirksam ab (research R10)
             */
            liftEffectiveAt?: string;
        };
        Approval: {
            /** Format: uuid */
            id: string;
            /** Format: date-time */
            createdAt: string;
            firstRun: boolean;
            /** @enum {string} */
            status: "PENDING" | "APPROVED";
            counts: {
                /** @description Zahl der Mandate (jedes einmal), maßgeblich für die Schwelle von 100 */
                mandates: number;
                /** @description Löschung nicht pflichtiger Angaben (X+4) */
                reduce: number;
                /** @description Einschränkung (X+4), nur mit Export, sonst 0 */
                restrict: number;
                /** @description vollständige Löschung (X+11) */
                erase: number;
                /** @description Reste von Fehlanlagen und Widersprüchen */
                eraseResidue: number;
            };
            approvedBy?: string;
            /** Format: date-time */
            approvedAt?: string;
        };
        RestoreState: {
            /** Format: date-time */
            startedAt: string;
            /** Format: date-time */
            holdsConfirmedAt?: string;
            holdsConfirmedBy?: string;
        };
        RetentionOverview: {
            holds: components["schemas"]["Hold"][];
            approval?: components["schemas"]["Approval"];
            restore?: components["schemas"]["RestoreState"];
        };
        ExportRequest: {
            /** @enum {string} */
            kind: "TAX_AUDIT" | "FULL";
            scope: components["schemas"]["ExportScope"];
            /** @description Pflicht und true bei FULL, verboten bei TAX_AUDIT (005 FR-024) */
            purposeConfirmed?: boolean;
        };
        ExportScope: {
            /** @enum {string} */
            type: "ALL" | "TRUSTED_PERSON" | "PERIOD";
            /**
             * Format: uuid
             * @description nur bei TRUSTED_PERSON
             */
            accountId?: string;
            /**
             * Format: date
             * @description nur bei PERIOD
             */
            from?: string;
            /**
             * Format: date
             * @description nur bei PERIOD
             */
            to?: string;
        };
        ExportScopeView: {
            /** @enum {string} */
            type: "ALL" | "TRUSTED_PERSON" | "PERIOD";
            /** @description Benutzerkennung bei TRUSTED_PERSON */
            username?: string;
            /** Format: date */
            from?: string;
            /** Format: date */
            to?: string;
        };
        ExportAccepted: {
            export: components["schemas"]["Export"];
            /** @description einmalig; nie gespeichert, nie protokolliert (005 FR-012) */
            password: string;
        };
        Export: {
            /** Format: uuid */
            id: string;
            /** @enum {string} */
            kind: "TAX_AUDIT" | "FULL";
            scope: components["schemas"]["ExportScopeView"];
            /** @enum {string} */
            status: "RUNNING" | "READY" | "FAILED" | "EXPIRED";
            /** Format: date-time */
            requestedAt: string;
            /** Format: date-time */
            finishedAt?: string;
            /** Format: date-time */
            expiresAt?: string;
            counts?: components["schemas"]["ExportCounts"];
            sha256?: string;
        };
        ExportCounts: {
            mandates: number;
            history: number;
            insuredSumTotal: string;
        };
        ExportOptions: {
            fullExportEnabled: boolean;
        };
        ExportTrustedPerson: {
            /** Format: uuid */
            accountId: string;
            username: string;
        };
    };
    responses: {
        /** @description Nachricht nach WebAuthn */
        WebAuthnMessage: {
            headers: {
                [name: string]: unknown;
            };
            content: {
                "application/json": Record<string, never>;
            };
        };
        /** @description Zehn Ersatzcodes, nur in dieser Antwort */
        RecoveryCodes: {
            headers: {
                [name: string]: unknown;
            };
            content: {
                "application/json": {
                    recoveryCodes: components["schemas"]["RecoveryCodeValue"][];
                };
            };
        };
        /** @description Code: USAGE_LIMIT_EXCEEDED; nichts geändert */
        LimitExceeded: {
            headers: {
                [name: string]: unknown;
            };
            content: {
                "application/problem+json": components["schemas"]["Problem"];
            };
        };
        /** @description Lesezugriff konnte nicht protokolliert werden oder eine Wiederherstellung läuft (Code RESTORE_IN_PROGRESS, 004 FR-016); keine Mandatsdaten */
        ReadNotLogged: {
            headers: {
                [name: string]: unknown;
            };
            content: {
                "application/problem+json": components["schemas"]["Problem"];
            };
        };
        /** @description Code: RESTORE_IN_PROGRESS – nach einer Wiederherstellung stehen fällige Löschungen aus (004 FR-016) */
        RestoreInProgress: {
            headers: {
                [name: string]: unknown;
            };
            content: {
                "application/problem+json": components["schemas"]["Problem"];
            };
        };
        /** @description Aktueller Anmeldeschritt */
        AuthState: {
            headers: {
                [name: string]: unknown;
            };
            content: {
                "application/json": components["schemas"]["AuthState"];
            };
        };
        /** @description Fehlerhafte Anfrage (Sicherheitsereignis INPUT_REJECTED) */
        BadRequest: {
            headers: {
                [name: string]: unknown;
            };
            content: {
                "application/problem+json": components["schemas"]["Problem"];
            };
        };
        /** @description Nicht angemeldet, Sitzung abgelaufen oder zweiter Faktor abgewiesen */
        Unauthorized: {
            headers: {
                [name: string]: unknown;
            };
            content: {
                "application/problem+json": components["schemas"]["Problem"];
            };
        };
        /** @description Falscher Anmeldeschritt, fehlende Rolle oder ungültiges CSRF-Token */
        Forbidden: {
            headers: {
                [name: string]: unknown;
            };
            content: {
                "application/problem+json": components["schemas"]["Problem"];
            };
        };
        /** @description Nicht vorhanden ODER fremd; beide Fälle sind identisch */
        NotFound: {
            headers: {
                [name: string]: unknown;
            };
            content: {
                "application/problem+json": components["schemas"]["Problem"];
            };
        };
        /** @description Codes: STALE_VERSION, ARCHIVED, ALREADY_TERMINATED, NOT_TERMINATED, TERMINATED, DELETION_PERIOD_EXPIRED, OBJECTION_NOT_POSSIBLE; seit 027 NOT_ARCHIVED, NO_DIRECT_DEBIT (Widerruf der Einzugsermächtigung); seit 020 VERSION_NOT_OPEN (Versicherungsschein ohne offene Version geändert), VERSION_ALREADY_OPEN, FIRST_VERSION (Version 1 lässt sich nicht verwerfen); seit 021 DOCUMENT_FAILED (Dokument der Version konnte beim Abschluss nicht erzeugt werden, nichts gespeichert), SETTINGS_INCOMPLETE (Briefkopf ohne Pflichtangaben: kein Mandat anlegen, keine Version abschließen; 021 FR-021); seit 023 TRUSTED_PERSON_INCOMPLETE (Name oder Telefon der Vertrauensperson fehlen oder sind nicht lesbar: kein Mandat anlegen, keine Version abschließen; SETTINGS_INCOMPLETE hat Vorrang; 023 FR-007); seit 030 WOULD_ARCHIVE (würde sofort archivieren, ohne dass davor gewarnt wurde) */
        Conflict: {
            headers: {
                [name: string]: unknown;
            };
            content: {
                "application/problem+json": components["schemas"]["Problem"];
            };
        };
        /** @description Feldfehler; nichts gespeichert (Sicherheitsereignis INPUT_REJECTED) */
        Invalid: {
            headers: {
                [name: string]: unknown;
            };
            content: {
                "application/problem+json": components["schemas"]["Problem"];
            };
        };
    };
    parameters: {
        ExportId: string;
        /** @description INSTANCE oder M-<Mandatsnummer> */
        HoldId: string;
        MandateId: components["schemas"]["RandomId"];
        /** @description ID einer Meldung an die Geschäftsstelle (046) */
        NoticeId: components["schemas"]["RandomId"];
        /** @description ID einer Frage an die Geschäftsstelle (050) */
        QuestionId: components["schemas"]["RandomId"];
        /** @description ID einer Übergabe von Mandaten (049) */
        TransferId: components["schemas"]["RandomId"];
        PositionId: components["schemas"]["RandomId"];
        /** @description ID eines Vorschlags (048) */
        ProposalId: components["schemas"]["RandomId"];
        /** @description ID einer Positionsvorlage (037) */
        TemplateId: components["schemas"]["RandomId"];
        /** @description Version des Mandats, auf der die Änderung beruht */
        Version: number;
        /** @description Verwendung des Logos (022) */
        LogoUsage: "program" | "certificate";
        /** @description Version des Logos, auf der die Änderung beruht (0 vor dem ersten Speichern) */
        LogoVersion: number;
    };
    requestBodies: {
        WebAuthnMessage: {
            content: {
                "application/json": Record<string, never>;
            };
        };
    };
    headers: never;
    pathItems: never;
}
export type $defs = Record<string, never>;
export interface operations {
    getSession: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            200: components["responses"]["AuthState"];
        };
    };
    login: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": {
                    username: string;
                    password: string;
                };
            };
        };
        responses: {
            200: components["responses"]["AuthState"];
            400: components["responses"]["BadRequest"];
            /** @description Neutral für falsche Daten, unbekanntes, gesperrtes oder deaktiviertes Konto und abgelaufenes Startpasswort */
            401: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            403: components["responses"]["Forbidden"];
        };
    };
    setInitialPassword: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": {
                    newPassword: string;
                };
            };
        };
        responses: {
            200: components["responses"]["AuthState"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            /** @description Codes: TOO_SHORT, TOO_LONG, CONTAINS_USERNAME, CONTAINS_CONTEXT_WORD, SAME_AS_START_PASSWORD, COMPROMISED */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Code: PASSWORD_CHECK_UNAVAILABLE; Prüfung auf kompromittierte Passwörter nicht möglich; nichts geändert */
            503: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    createInitialRecoveryCodes: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            200: components["responses"]["RecoveryCodes"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    acknowledgeRecoveryCodes: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            200: components["responses"]["AuthState"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            /** @description REGISTRATION_EXPIRED – neutral für Fristablauf und ungültig gewordenen Code (002 FR-009) */
            410: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    useRecoveryCode: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": {
                    recoveryCode: components["schemas"]["RecoveryCodeValue"];
                };
            };
        };
        responses: {
            200: components["responses"]["AuthState"];
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            /**
             * @description Forbidden wie üblich; nach beiden richtigen Faktoren außerdem ACCOUNT_LOCKED (gesperrtes
             *     Konto, 003 FR-007) oder RESET_PENDING (Zurücksetzen ausstehend, 003 FR-011), jeweils ohne
             *     Sitzung. Ein verwendeter Ersatzcode bleibt verbraucht.
             */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    logout: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /**
             * @description Sitzung beendet und Sitzungs-Cookie gelöscht. Clear-Site-Data enthält "cache" und
             *     "storage", nicht "cookies", damit das Gerät bekannt bleibt (FR-062).
             */
            204: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            403: components["responses"]["Forbidden"];
        };
    };
    reauthenticate: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": {
                    password: string;
                };
            };
        };
        responses: {
            200: components["responses"]["AuthState"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    changePassword: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": {
                    currentPassword: string;
                    newPassword: string;
                };
            };
        };
        responses: {
            /** @description Geändert; neue Sitzungs-ID */
            204: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            401: components["responses"]["Unauthorized"];
            /** @description Code: REAUTHENTICATION_REQUIRED, wenn die erneute Anmeldung fehlt oder älter als 5 Minuten ist */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Feldfehler: currentPassword WRONG_PASSWORD; newPassword TOO_SHORT, TOO_LONG, CONTAINS_USERNAME, CONTAINS_CONTEXT_WORD, SAME_AS_CURRENT_PASSWORD, COMPROMISED */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Prüfung auf kompromittierte Passwörter nicht möglich; nichts geändert */
            503: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    listPasskeys: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Eigene Passkeys */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": {
                        credentialId: string;
                        label: string;
                        /** Format: date-time */
                        createdAt: string;
                        /** Format: date-time */
                        lastUsedAt?: string | null;
                    }[];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    regenerateRecoveryCodes: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            200: components["responses"]["RecoveryCodes"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    listSessions: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Aktive Sitzungen; sessionRef ist nicht die Sitzungs-ID */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": {
                        sessionRef: components["schemas"]["RandomId"];
                        /** Format: date-time */
                        createdAt: string;
                        /** Format: date-time */
                        lastAccessAt: string;
                        userAgent?: string;
                        sourceAddress?: string;
                        current: boolean;
                    }[];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    terminateSession: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                sessionRef: components["schemas"]["RandomId"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Beendet */
            204: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
        };
    };
    terminateOtherSessions: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Beendet */
            204: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    passkeyAssertionOptions: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            200: components["responses"]["WebAuthnMessage"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    passkeyLogin: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: components["requestBodies"]["WebAuthnMessage"];
        responses: {
            200: components["responses"]["WebAuthnMessage"];
            401: components["responses"]["Unauthorized"];
            /**
             * @description Forbidden wie üblich; nach beiden richtigen Faktoren außerdem ACCOUNT_LOCKED (gesperrtes
             *     Konto, 003 FR-007) oder RESET_PENDING (Zurücksetzen ausstehend, 003 FR-011), jeweils ohne
             *     Sitzung. Ein verwendeter Ersatzcode bleibt verbraucht.
             */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    passkeyCreationOptions: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            200: components["responses"]["WebAuthnMessage"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    registerPasskey: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: components["requestBodies"]["WebAuthnMessage"];
        responses: {
            200: components["responses"]["WebAuthnMessage"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    removePasskey: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                credentialId: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Entfernt */
            204: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            /** @description Code: LAST_PASSKEY */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    acknowledgeNotice: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Hinweis entfernt (auch wenn keiner vorlag) */
            204: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    getAccessHistory: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Verlauf ohne Vermerk und ohne handelnden Administrator */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["AccessHistory"];
                };
            };
            401: components["responses"]["Unauthorized"];
        };
    };
    redeemInvitation: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": {
                    code: string;
                };
            };
        };
        responses: {
            200: components["responses"]["AuthState"];
            /**
             * @description INVITATION_REJECTED – neutral für falschen, abgelaufenen, widerrufenen und
             *     benutzten Code (FR-009); auch für Formfehler des Codes.
             */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            403: components["responses"]["Forbidden"];
            /** @description TOO_MANY_ATTEMPTS – Wartezeit dieses Browsers oder Obergrenze der Instanz (FR-010, FR-022) */
            429: {
                headers: {
                    "Retry-After"?: number;
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    setRegistrationPassword: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": {
                    newPassword: string;
                };
            };
        };
        responses: {
            200: components["responses"]["AuthState"];
            400: components["responses"]["BadRequest"];
            403: components["responses"]["Forbidden"];
            /** @description REGISTRATION_EXPIRED – Frist abgelaufen oder Code inzwischen ungültig */
            410: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Passwortregel verletzt (Codes wie 001 initial-password) */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Prüfung auf kompromittierte Passwörter nicht möglich (001-FR-006) */
            503: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    abortRegistration: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Abgebrochen; Sitzung ist anonym */
            204: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            403: components["responses"]["Forbidden"];
        };
    };
    redeemResetCode: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": {
                    username: string;
                    code: string;
                };
            };
        };
        responses: {
            200: components["responses"]["AuthState"];
            /**
             * @description RESET_REJECTED – neutral für unbekannte Benutzerkennung, falschen, abgelaufenen,
             *     widerrufenen, ersetzten oder benutzten Code, Code eines anderen Kontos und gesperrtes
             *     Konto (FR-012); auch für Formfehler.
             */
            400: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            403: components["responses"]["Forbidden"];
            /** @description TOO_MANY_ATTEMPTS – Wartezeit dieses Browsers oder Obergrenze der Instanz */
            429: {
                headers: {
                    "Retry-After"?: number;
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    setResetPassword: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": {
                    newPassword: string;
                };
            };
        };
        responses: {
            200: components["responses"]["AuthState"];
            400: components["responses"]["BadRequest"];
            403: components["responses"]["Forbidden"];
            /** @description RESET_EXPIRED – Frist abgelaufen, Code inzwischen ungültig oder Konto gesperrt */
            410: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Passwortregel verletzt (Codes wie 001 initial-password) */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            /** @description PASSWORD_CHECK_UNAVAILABLE oder TRY_AGAIN_LATER */
            503: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
        };
    };
    abortReset: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Abgebrochen */
            204: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            403: components["responses"]["Forbidden"];
        };
    };
    listOpenInvitations: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Nach Erzeugung absteigend; höchstens 20 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["InvitationSummary"][];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    createInvitation: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": {
                    note: string;
                };
            };
        };
        responses: {
            /** @description Erzeugt */
            201: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["InvitationSummary"] & {
                        code: string;
                    };
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            /** @description REAUTHENTICATION_REQUIRED (erneute Anmeldung ≤ 5 min, FR-001) oder fehlende Rolle */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description TOO_MANY_OPEN_INVITATIONS (20 offen) oder ORGANISATION_MISSING (noch keine Organisation angelegt, 006 FR-004) */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            422: components["responses"]["Invalid"];
            /** @description USAGE_LIMIT_EXCEEDED (10 je Tag und Administrator) */
            429: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    revokeInvitation: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                invitationId: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Widerrufen */
            204: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            /** @description NOT_OPEN – bereits benutzt, widerrufen oder abgelaufen */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    listPendingAccounts: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Nach Anlage aufsteigend */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["PendingAccount"][];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    approveAccount: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                accountId: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Freigeschaltet; wirkt mit der nächsten Anfrage des Kontos */
            204: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            401: components["responses"]["Unauthorized"];
            /** @description REAUTHENTICATION_REQUIRED (erneute Anmeldung ≤ 5 min, FR-016) oder fehlende Rolle */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            404: components["responses"]["NotFound"];
            /** @description NOT_PENDING – bereits entschieden (Story 3, Szenario 4) */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    rejectAccount: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                accountId: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Abgelehnt; Sitzungen beendet */
            204: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            /** @description NOT_PENDING */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    getTrustedPersonDetails: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Die eigenen Angaben */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["TrustedPersonDetails"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            /** @description DETAILS_UNREADABLE */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    changeTrustedPersonDetails: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["TrustedPersonDetailsInput"];
            };
        };
        responses: {
            /** @description Gespeichert */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["TrustedPersonDetails"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            /** @description REAUTHENTICATION_REQUIRED oder fehlende Rolle */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description STALE_VERSION oder DETAILS_UNREADABLE */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            422: components["responses"]["Invalid"];
            429: components["responses"]["LimitExceeded"];
        };
    };
    getOutputProfiles: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Die Profile */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["OutputProfiles"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    changeOutputProfiles: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["OutputProfilesInput"];
            };
        };
        responses: {
            /** @description Gespeichert */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["OutputProfiles"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            /** @description STALE_VERSION */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            422: components["responses"]["Invalid"];
            429: components["responses"]["LimitExceeded"];
        };
    };
    getLegacyImportStatus: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Ohne Einstellung oder Schlüssel false */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["LegacyImportStatus"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    previewLegacyImport: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "multipart/form-data": {
                    /**
                     * Format: binary
                     * @description *.zip oder *.vera
                     */
                    file: string;
                    /** @description Eingegebene Mandatsnummern für Dateien ohne gültige Nummer (FR-003) */
                    assignments?: components["schemas"]["LegacyAssignment"][];
                };
            };
        };
        responses: {
            /** @description Vorschau; nichts gespeichert */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["LegacyPreview"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            /** @description IMPORT_DISABLED oder fehlende Rolle */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description SETTINGS_INCOMPLETE oder TRUSTED_PERSON_INCOMPLETE */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Anfrage größer als 25 MB */
            413: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            /**
             * @description PACKAGE_REJECTED mit reason TOO_MANY_ENTRIES, TOO_LARGE_UNPACKED, SUSPICIOUS_RATIO,
             *     NOT_A_ZIP oder NO_VERA_FILES; oder VALIDATION_FAILED für assignments
             */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["LegacyProblem"];
                };
            };
            429: components["responses"]["LimitExceeded"];
        };
    };
    importLegacyFiles: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "multipart/form-data": {
                    /** Format: binary */
                    file: string;
                    decisions: components["schemas"]["LegacyDecision"][];
                };
            };
        };
        responses: {
            /** @description Ergebnis je Datei */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["LegacyImportResults"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            /** @description IMPORT_DISABLED oder fehlende Rolle */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description SETTINGS_INCOMPLETE oder TRUSTED_PERSON_INCOMPLETE */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Anfrage größer als 25 MB */
            413: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            /**
             * @description PACKAGE_REJECTED wie bei der Vorschau oder VALIDATION_FAILED: Entscheidung ohne passende
             *     Datei (NOT_FOUND), REPLACE unzulässig (REPLACE_NOT_ALLOWED), validFrom fehlt oder ist
             *     verboten (REQUIRED, NOT_ALLOWED), weder oder beide von mandateNumber und newNumber
             *     (NUMBER_OR_NEW_NUMBER)
             */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["LegacyProblem"];
                };
            };
            429: components["responses"]["LimitExceeded"];
        };
    };
    listDrafts: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Höchstens 500 Einträge */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DraftList"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    saveDraft: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["DraftInput"];
            };
        };
        responses: {
            /** @description Gesichert */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DraftSaved"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            /** @description ARCHIVED (Mandat archiviert) */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Anfrage größer als 64 KB; mit 32 KB je Entwurf bei zulässigen Eingaben nicht erreichbar */
            413: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            /**
             * @description Feldfehler: unbekanntes Feld (UNKNOWN_FIELD), zu lang (TOO_LONG), Steuerzeichen
             *     (INVALID_CHARACTERS), falscher Typ (INVALID_TYPE), mandateId fehlt oder überflüssig,
             *     objectId bei MANDATE_* (REQUIRED, NOT_ALLOWED), mehr als 32 KB (DRAFT_TOO_LARGE), mehr
             *     als 500 Entwürfe (TOO_MANY_DRAFTS)
             */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            429: components["responses"]["LimitExceeded"];
        };
    };
    countDrafts: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Anzahl, davon Entwürfe für nie gespeicherte neue Mandate und offene Entwürfe */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DraftCount"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    getDraft: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                draftId: components["schemas"]["RandomId"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Entwurf */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Draft"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
        };
    };
    deleteDraft: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                draftId: components["schemas"]["RandomId"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Gelöscht */
            204: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
        };
    };
    markDraftSaved: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                draftId: components["schemas"]["RandomId"];
            };
            cookie?: never;
        };
        requestBody?: {
            content: {
                "application/json": components["schemas"]["DraftBinding"];
            };
        };
        responses: {
            /** @description Vermerkt */
            204: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            422: components["responses"]["Invalid"];
        };
    };
    getTrustedPersonDetailsHistory: {
        parameters: {
            query?: {
                /** @description Zeitpunkt des ältesten Eintrags der vorigen Seite; ohne ihn die neuesten Einträge */
                before?: string;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Höchstens 100 Einträge; more zeigt ältere Einträge an */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["TrustedPersonDetailsHistory"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            /** @description DETAILS_UNREADABLE */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    listAccounts: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Nach Benutzerkennung sortiert */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ManagedAccount"][];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    changeRoles: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                accountId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": {
                    roles: ("TRUSTED_PERSON" | "ADMINISTRATOR" | "EXPORT" | "DIRECT_DEBIT" | "OFFICE_MANAGER" | "OFFICE_CLERK")[];
                };
            };
        };
        responses: {
            /** @description Geändert; wirkt mit der nächsten Anfrage des Kontos */
            204: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            /** @description REAUTHENTICATION_REQUIRED, OWN_ACCOUNT oder fehlende Rolle */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            404: components["responses"]["NotFound"];
            /** @description LAST_ADMINISTRATOR oder NOT_ACTIVE (auch gesperrt oder Zurücksetzen ausstehend, 003 FR-002) */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    lockAccount: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                accountId: string;
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": {
                    note: string;
                };
            };
        };
        responses: {
            /** @description Gesperrt; Sitzungen beendet, bekannte Geräte vergessen */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ManagedAccount"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            /** @description REAUTHENTICATION_REQUIRED, OWN_ACCOUNT oder fehlende Rolle */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            404: components["responses"]["NotFound"];
            /** @description ALREADY_LOCKED, LAST_ADMINISTRATOR oder ACTOR_NOT_ACTIVE (gleichzeitiges gegenseitiges Sperren) */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description USAGE_LIMIT_EXCEEDED – 10 Sperren je Administrator und Kalendertag (FR-015) */
            429: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    unlockAccount: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                accountId: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Entsperrt; Vermerk gelöscht, Hinweis für die nächste Anmeldung gesetzt */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ManagedAccount"];
                };
            };
            401: components["responses"]["Unauthorized"];
            /** @description REAUTHENTICATION_REQUIRED, OWN_ACCOUNT oder fehlende Rolle */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            404: components["responses"]["NotFound"];
            /** @description NOT_LOCKED */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    createResetCode: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                accountId: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Erzeugt */
            201: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": {
                        /** @description 12 Zeichen in drei Viererblöcken */
                        code: string;
                        /** Format: date-time */
                        expiresAt: string;
                        account: components["schemas"]["ManagedAccount"];
                    };
                };
            };
            401: components["responses"]["Unauthorized"];
            /** @description REAUTHENTICATION_REQUIRED, OWN_ACCOUNT oder fehlende Rolle */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            404: components["responses"]["NotFound"];
            /** @description LAST_ADMINISTRATOR, ACTOR_NOT_ACTIVE oder TOO_MANY_OPEN_RESET_CODES (20 je Instanz, FR-010) */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description USAGE_LIMIT_EXCEEDED – 10 Rücksetzcodes je Administrator und Kalendertag (FR-015) */
            429: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    revokeResetCode: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                accountId: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Widerrufen */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ManagedAccount"];
                };
            };
            401: components["responses"]["Unauthorized"];
            /** @description REAUTHENTICATION_REQUIRED, OWN_ACCOUNT oder fehlende Rolle */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            404: components["responses"]["NotFound"];
            /** @description NOT_RESET_PENDING */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    getRetentionOverview: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Sperren, offene Freigabe, Zustand nach Wiederherstellung */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["RetentionOverview"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    setDeletionHold: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["HoldInput"];
            };
        };
        responses: {
            /** @description gesetzt */
            201: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Hold"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            /** @description REAUTHENTICATION_REQUIRED oder fehlende Rolle */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description HOLD_EXISTS (für diesen Umfang besteht bereits eine Sperre) */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            422: components["responses"]["Invalid"];
        };
    };
    requestHoldLift: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description INSTANCE oder M-<Mandatsnummer> */
                holdId: components["parameters"]["HoldId"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Aufhebung angesetzt */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Hold"];
                };
            };
            401: components["responses"]["Unauthorized"];
            /** @description REAUTHENTICATION_REQUIRED oder fehlende Rolle */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            404: components["responses"]["NotFound"];
            /** @description LIFT_ALREADY_REQUESTED */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    revokeHoldLift: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description INSTANCE oder M-<Mandatsnummer> */
                holdId: components["parameters"]["HoldId"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Sperre wirkt ohne angesetzte Aufhebung weiter */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Hold"];
                };
            };
            401: components["responses"]["Unauthorized"];
            /** @description REAUTHENTICATION_REQUIRED oder fehlende Rolle */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            404: components["responses"]["NotFound"];
            /** @description NO_LIFT_REQUESTED */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    approveRetentionRun: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                approvalId: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description freigegeben; der nächste Lauf führt die angezeigten Löschungen aus */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Approval"];
                };
            };
            401: components["responses"]["Unauthorized"];
            /** @description REAUTHENTICATION_REQUIRED oder fehlende Rolle */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            404: components["responses"]["NotFound"];
            /** @description APPROVAL_NOT_PENDING (bereits freigegeben, ersetzt oder ausgeführt) */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    confirmHoldsAfterRestore: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description bestätigt */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["RestoreState"];
                };
            };
            401: components["responses"]["Unauthorized"];
            /** @description REAUTHENTICATION_REQUIRED oder fehlende Rolle */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description NO_RESTORE_IN_PROGRESS oder ALREADY_CONFIRMED */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    createMandate: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": {
                    /** Format: uuid */
                    creationRequestId: string;
                    content: components["schemas"]["NewMandateInput"];
                };
            };
        };
        responses: {
            /** @description Wiederholtes Absenden mit gleichem Inhalt; vorhandenes Mandat */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Mandate"];
                };
            };
            /** @description Angelegt */
            201: {
                headers: {
                    Location?: string;
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Mandate"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            /** @description Codes: ALREADY_CREATED (mit mandateId), MANDATE_NUMBERS_EXHAUSTED; seit 021 SETTINGS_INCOMPLETE (Briefkopf ohne Pflichtangaben, 021 FR-021); seit 023 TRUSTED_PERSON_INCOMPLETE (Name oder Telefon der Vertrauensperson fehlen, 023 FR-007) */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /**
             * @description Feldfehler; ohne insuredSums stehen alle Summen auf 0.00 (033 FR-002). Mitgeschickte Summen
             *     werden geprüft: insuredSums.<Summe 1 bis 4> COMPUTED_FROM_POSITIONS, wenn eine der Summen
             *     harvestValue, deadStock, deadStockCommercial, deadStockSingleItems, livestock oder
             *     householdContents nicht 0.00 ist (ein neues Mandat hat keine Positionen; 017 FR-002), und
             *     insuredSums.clearanceAndSalvageCosts ABOVE_LIMIT, wenn die Aufräumungs- und
             *     Rettungskosten über dem Höchstbetrag liegen (übrige Summen × p ÷ (100 − p), auf Cent
             *     abgerundet, p = Höchstanteil aus /api/organisation/sum-limits; 013 FR-012). Geprüft wird
             *     COMPUTED_FROM_POSITIONS vor ABOVE_LIMIT.
             */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    listMandates: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["MandateListRequest"];
            };
        };
        responses: {
            /** @description Seite ohne Bankverbindungen; liegt die verlangte hinter dem Ende, die letzte vorhandene */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["MandatePage"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            /** @description Feldfehler: query (TOO_SHORT, TOO_LONG, INVALID_CHARACTERS); page und size (OUT_OF_RANGE) */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["ReadNotLogged"];
        };
    };
    listTransfers: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Die Übergaben */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["MandateTransfers"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["ReadNotLogged"];
        };
    };
    offerTransfer: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["TransferOffer"];
            };
        };
        responses: {
            /** @description Das offene Angebot */
            201: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["MandateTransfer"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            /** @description REAUTHENTICATION_REQUIRED, wenn die Anmeldung mit beiden Faktoren länger als 5 Minuten zurückliegt; sonst fehlt Rolle oder Faktor */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Mindestens ein Mandat ist kein eigenes oder nicht verfügbar */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description MANDATE_UNSETTLED (offene Version oder offener Entwurf) oder ALREADY_OFFERED (steht in einem offenen Angebot) */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Feldfehler: mandateIds (REQUIRED, TOO_MANY, DUPLICATE), to (REQUIRED, NOT_ALLOWED), reason (REQUIRED, NOT_ALLOWED) */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["ReadNotLogged"];
        };
    };
    countTransfers: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Die Zahl */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["TransferCount"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    listTransferCandidates: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Die Auswahl */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["TransferCandidates"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["ReadNotLogged"];
        };
    };
    acceptTransfer: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID einer Übergabe von Mandaten (049) */
                transferId: components["parameters"]["TransferId"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Die Übergabe mit ihrem neuen Stand */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["MandateTransfer"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            /** @description TRANSFER_CLOSED, PERSON_NOT_LOCKED (Angebot nach Ausfall, Konto inzwischen entsperrt) oder NOTHING_TRANSFERABLE (kein Mandat kann übergehen; das Angebot bleibt offen) */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["ReadNotLogged"];
        };
    };
    refuseTransfer: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID einer Übergabe von Mandaten (049) */
                transferId: components["parameters"]["TransferId"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Die Übergabe mit ihrem neuen Stand */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["MandateTransfer"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            /** @description TRANSFER_CLOSED, wenn schon entschieden ist */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["ReadNotLogged"];
        };
    };
    withdrawTransfer: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID einer Übergabe von Mandaten (049) */
                transferId: components["parameters"]["TransferId"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Die Übergabe mit ihrem neuen Stand */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["MandateTransfer"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            /** @description TRANSFER_CLOSED, wenn schon entschieden ist */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["ReadNotLogged"];
        };
    };
    listOpenQueries: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Höchstens 100 Mandate */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["OpenQueries"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["ReadNotLogged"];
        };
    };
    listDueReviews: {
        parameters: {
            query?: {
                /** @description Seite ab 0; liegt sie hinter dem Ende, die letzte vorhandene */
                page?: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Seite ohne Beträge */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DueReviewPage"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            /** @description Feldfehler: page (OUT_OF_RANGE) */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["ReadNotLogged"];
        };
    };
    countDueReviews: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Die Zahl */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["DueReviewCount"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    searchPositions: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["PositionSearchRequest"];
            };
        };
        responses: {
            /** @description Treffer, höchstens 200 */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["PositionSearchResult"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            /** @description Mandat fremd, unbekannt, gelöscht, eingeschränkt oder Kennung falsch geformt (immer gleich); Version nicht vorhanden */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /**
             * @description Feldfehler: query (REQUIRED, TOO_SHORT, TOO_LONG, INVALID_CHARACTERS); versionNumber
             *     ohne mandateId und includeArchived mit mandateId (NOT_ALLOWED)
             */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["ReadNotLogged"];
        };
    };
    getMandate: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Vollständiges eigenes Mandat; der Lesezugriff ist protokolliert */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Mandate"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["ReadNotLogged"];
        };
    };
    updateMandate: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": {
                    version: number;
                    content: components["schemas"]["MandateInput"];
                    /** @description 010 FR-030: Wird das Mandat optierend und hat die Vertrauensperson der Umrechnung zugestimmt, der heute gültige Umsatzsteuersatz (z. B. "19"). Die Beträge aller Positionen außer Häuslichem Inventar werden je Stück netto gerechnet und auf volle 50 € aufgerundet; die Summen in content müssen dazu passen. Sonst 422 am Feld positionsVatRate (NOT_ALLOWED, FORMAT). */
                    positionsVatRate?: string | null;
                };
            };
        };
        responses: {
            /** @description Gespeichert; ohne inhaltliche Änderung bleibt die Version gleich */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Mandate"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            409: components["responses"]["Conflict"];
            /**
             * @description Feldfehler; u. a. insuredSums.<Summe 1 bis 4> COMPUTED_FROM_POSITIONS, wenn eine der Summen
             *     harvestValue, deadStock, deadStockCommercial, deadStockSingleItems, livestock oder
             *     householdContents von Betrag × Anzahl ihrer Positionen abweicht, ohne Positionen von 0.00
             *     (017 FR-002), und insuredSums.clearanceAndSalvageCosts ABOVE_LIMIT (013 FR-012); beides
             *     geprüft mit den Summen nach einer etwaigen Umrechnung der Positionen,
             *     COMPUTED_FROM_POSITIONS vor ABOVE_LIMIT
             */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    previewTermination: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": {
                    /**
                     * Format: date
                     * @description Frühester Eingang bei der Vertrauensperson oder bei der Geschäftsstelle; Pflicht außer bei NON_PAYMENT, dort unzulässig; bei ACQUIRER_IMMEDIATE und ACQUIRER_YEAR_END vom Übergang bis acquirerTerminationUntil (042 FR-011)
                     */
                    receivedOn?: string;
                    /**
                     * Format: date
                     * @description Wirksamkeitstag laut Bescheid, nicht in der Zukunft; Pflicht bei NON_PAYMENT, sonst unzulässig
                     */
                    endsOn?: string;
                    kind: components["schemas"]["TerminationKind"];
                };
            };
        };
        responses: {
            /** @description Vertragsende und Zeitpunkt der Archivierung; ändert nichts (FR-027, FR-069) */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["TerminationPreview"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            409: components["responses"]["Conflict"];
            422: components["responses"]["Invalid"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    listVersions: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Versionen */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["VersionList"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    openVersion: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": {
                    version: number;
                };
            };
        };
        responses: {
            /** @description Mandat mit offener Version */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Mandate"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            409: components["responses"]["Conflict"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    closeVersion: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": {
                    version: number;
                    /**
                     * Format: date
                     * @description Ab Version 2 Pflicht: frühestens heute, höchstens heute plus versionValidFromMonths Monate, nicht vor der Vorversion (FR-005, FR-019); bei Version 1 ignoriert, es gilt „gültig ab“ des Mandats
                     */
                    validFrom?: string;
                    /**
                     * Format: date
                     * @description Aushändigung von Versicherungsschein und Satzung (033 FR-006 bis FR-008): bei Version 1 Pflicht, nicht nach dem Tag des Abschlusses und höchstens documentsHandoverDays Tage davor (Europe/Berlin), danach nur mit correctHandover änderbar (039); dieselbe Regel gilt für eine Version mit Wechsel des Versicherungsnehmers (042 FR-008); sonst ab Version 2 und bei Version 1 eines übernommenen Mandats (openVersion.takenOver) unzulässig (FR-013)
                     */
                    documentsHandedOverOn?: string;
                };
            };
        };
        responses: {
            /** @description Mandat nach dem Abschluss */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Mandate"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            409: components["responses"]["Conflict"];
            /** @description validFrom mit REQUIRED, FORMAT oder DATE_RANGE; documentsHandedOverOn mit REQUIRED, FORMAT oder DATE_RANGE bei Version 1 und bei einer Version mit Wechsel des Versicherungsnehmers (042 FR-008), sonst NOT_ALLOWED ab Version 2 und bei übernommenen Mandaten (033 FR-006 bis FR-008, FR-013); version mit NO_CHANGES (Version ohne Änderung) */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    discardVersion: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": {
                    version: number;
                };
            };
        };
        responses: {
            /** @description Mandat nach dem Verwerfen */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Mandate"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            409: components["responses"]["Conflict"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    getContributionFloors: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Je Wirtschaftsjahr mit Stichtag ein Eintrag, ältestes zuerst */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ContributionFloors"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            /** @description VERSION_NOT_OPEN */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    resetVersionItem: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": {
                    version: number;
                    /** @enum {string} */
                    kind: "POSITION" | "GROUP" | "BUILDING";
                    itemId: string;
                };
            };
        };
        responses: {
            /** @description Mandat nach dem Zurücksetzen */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Mandate"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            409: components["responses"]["Conflict"];
            /** @description kind mit FORMAT; itemId mit NOT_CHANGED (unbekannt oder unverändert) */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    getVersion: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
                number: number;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Stand der Version */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["VersionState"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    getVersionDocument: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
                number: number;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Das PDF */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/pdf": string;
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            /** @description DOCUMENT_DAMAGED */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    getVersionOutput: {
        parameters: {
            query: {
                kind: components["schemas"]["OutputKind"];
                /** @description Kennung eines Profils aus getOutputProfiles */
                profile: string;
            };
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
                number: number;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Das PDF */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/pdf": string;
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            /** @description PROFILE_NOT_AVAILABLE, DOCUMENT_DAMAGED, ANNEX_TEXT_MISSING, CREDITOR_MISSING oder NO_DIRECT_DEBIT */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    getVersionOutputDocument: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
                number: number;
                document: components["schemas"]["OutputDocument"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Das PDF */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/pdf": string;
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            /** @description DOCUMENT_DAMAGED, ANNEX_TEXT_MISSING, CREDITOR_MISSING oder NO_DIRECT_DEBIT */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    getVersionHistory: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Historie */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["VersionHistory"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    terminateMandate: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": {
                    version: number;
                    /**
                     * @description Ausdrückliche Bestätigung nach Nachfrage mit Folgen (FR-072)
                     * @constant
                     */
                    confirmed: true;
                    /**
                     * Format: date
                     * @description Frühester Eingang bei der Vertrauensperson oder bei der Geschäftsstelle; Pflicht außer bei NON_PAYMENT, dort unzulässig; bei ACQUIRER_IMMEDIATE und ACQUIRER_YEAR_END vom Übergang bis acquirerTerminationUntil (042 FR-011)
                     */
                    receivedOn?: string;
                    /**
                     * Format: date
                     * @description Wirksamkeitstag laut Bescheid, nicht in der Zukunft; Pflicht bei NON_PAYMENT, sonst unzulässig
                     */
                    endsOn?: string;
                    kind: components["schemas"]["TerminationKind"];
                    /** @description Ob vor der sofortigen Archivierung gewarnt wurde (TerminationPreview); bei NON_PAYMENT immer true */
                    archivesImmediately: boolean;
                };
            };
        };
        responses: {
            /** @description Kündigung gespeichert (bei Vertragsende in einem früheren Jahr sofort archiviert) oder Ausschluss gespeichert und Mandat archiviert */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Mandate"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            409: components["responses"]["Conflict"];
            422: components["responses"]["Invalid"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    removeErroneousTermination: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": {
                    version: number;
                    /** @constant */
                    confirmed: true;
                };
            };
        };
        responses: {
            /** @description Kündigung und Schreiben entfernt */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Mandate"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            409: components["responses"]["Conflict"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    revokeTermination: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": {
                    version: number;
                    /**
                     * Format: date
                     * @description Frühester Eingang bei der Vertrauensperson oder bei der Geschäftsstelle
                     */
                    receivedOn: string;
                };
            };
        };
        responses: {
            /** @description Kündigung zurückgenommen; ein Ausschluss ist nicht rücknehmbar */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Mandate"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            409: components["responses"]["Conflict"];
            422: components["responses"]["Invalid"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    undoErroneousRevocation: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": {
                    version: number;
                    /** @constant */
                    confirmed: true;
                    /** @description Ob die Nachfrage vor der sofortigen Archivierung gewarnt hat (Mandate.revocationUndo) */
                    archivesImmediately: boolean;
                };
            };
        };
        responses: {
            /** @description Kündigung gilt wieder; liegt ihr Vertragsende in einem früheren Jahr, ist das Mandat archiviert */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Mandate"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            409: components["responses"]["Conflict"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    getLetter: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
                /** @description Laufende Nummer der Kündigung im Mandat ab 1, siehe Termination und PastTermination */
                number: number;
                /** @description Kündigungs- oder Rücknahmeschreiben */
                kind: "termination" | "revocation";
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Das Schreiben */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/pdf": string;
                    "image/jpeg": string;
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    storeLetter: {
        parameters: {
            query: {
                /** @description Version des Mandats, auf der die Änderung beruht */
                version: components["parameters"]["Version"];
                /** @description Bestätigung, nur am archivierten Mandat nötig (030 FR-014) */
                confirmed?: boolean;
            };
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
                /** @description Laufende Nummer der Kündigung im Mandat ab 1, siehe Termination und PastTermination */
                number: number;
                /** @description Kündigungs- oder Rücknahmeschreiben */
                kind: "termination" | "revocation";
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/pdf": string;
                "image/jpeg": string;
                "image/png": string;
            };
        };
        responses: {
            /** @description Gespeichert; Mandat mit neuer Version */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Mandate"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            409: components["responses"]["Conflict"];
            /** @description Größer als 10 MB */
            413: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            /** @description Weder application/pdf noch image/jpeg oder image/png */
            415: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            422: components["responses"]["Invalid"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    deleteLetter: {
        parameters: {
            query: {
                /** @description Version des Mandats, auf der die Änderung beruht */
                version: components["parameters"]["Version"];
            };
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
                /** @description Laufende Nummer der Kündigung im Mandat ab 1, siehe Termination und PastTermination */
                number: number;
                /** @description Kündigungs- oder Rücknahmeschreiben */
                kind: "termination" | "revocation";
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Entfernt; Mandat mit neuer Version */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Mandate"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            409: components["responses"]["Conflict"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    listSignedDocuments: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Dokumente ohne Inhalt */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["SignedDocumentList"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    storeSignedDocument: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "multipart/form-data": {
                    /**
                     * Format: binary
                     * @description PDF, JPEG oder PNG
                     */
                    file: string;
                    details: components["schemas"]["SignedDocumentInput"];
                };
            };
        };
        responses: {
            /** @description Abgelegt */
            201: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["SignedDocument"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            409: components["responses"]["Conflict"];
            /** @description Anfrage größer als 10 MB und 64 KB */
            413: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            /** @description Kein multipart/form-data */
            415: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            422: components["responses"]["Invalid"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    getSignedDocument: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
                /** @description Kennung aus SignedDocument */
                documentId: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Das Dokument */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/pdf": string;
                    "image/jpeg": string;
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    deleteSignedDocument: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
                /** @description Kennung aus SignedDocument */
                documentId: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Entfernt */
            204: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            409: components["responses"]["Conflict"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    revokeDirectDebit: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": {
                    version: number;
                    /**
                     * @description Ausdrückliche Bestätigung nach Nachfrage mit Folgen
                     * @constant
                     */
                    confirmed: true;
                    /** @description Version des Wechsels, dessen bisheriger Versicherungsnehmer widerruft (042 FR-014); ohne Angabe der aktuelle */
                    versionNumber?: number;
                };
            };
        };
        responses: {
            /** @description Einzugsermächtigung widerrufen, Bankverbindung entfernt */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Mandate"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            409: components["responses"]["Conflict"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    getHandoverCorrection: {
        parameters: {
            query?: {
                /** @description Version, deren Aushändigung berichtigt wird: 1 (Voreinstellung) oder eine Version mit Wechsel des Versicherungsnehmers (042 FR-010) */
                versionNumber?: number;
            };
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Erlaubter Zeitraum und Dauer der Widerspruchsfrist */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["HandoverCorrectionRange"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            409: components["responses"]["Conflict"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    correctHandover: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": {
                    version: number;
                    /**
                     * @description Ausdrückliche Bestätigung nach Nachfrage mit Folgen
                     * @constant
                     */
                    confirmed: true;
                    /**
                     * @description 1 oder die Version mit Wechsel des Versicherungsnehmers (042 FR-010)
                     * @default 1
                     */
                    versionNumber?: number;
                    /**
                     * Format: date
                     * @description Richtiges Datum: vom Tag des Abschlusses der Version minus Höchstzahl der Tage bis zu diesem Tag (Europe/Berlin)
                     */
                    documentsHandedOverOn: string;
                    /** @description Begründung, ohne Leerraum am Rand; mehrzeilig */
                    reason: string;
                };
            };
        };
        responses: {
            /** @description Datum berichtigt */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Mandate"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            409: components["responses"]["Conflict"];
            422: components["responses"]["Invalid"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    listMandateQueries: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Alle Rückfragen; der Lesezugriff ist protokolliert */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["MandateQueries"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["ReadNotLogged"];
        };
    };
    answerMandateQuery: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
                queryId: components["schemas"]["RandomId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["QueryText"];
            };
        };
        responses: {
            /** @description Alle Rückfragen nach der Antwort */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["MandateQueries"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            /** @description QUERY_NOT_OPEN (beantwortet oder geschlossen) */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Feldfehler: text (REQUIRED, LENGTH, INVALID_CHARACTERS) */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["ReadNotLogged"];
        };
    };
    getSumReview: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Stand der Überprüfung; der Lesezugriff ist protokolliert */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["SumReview"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["ReadNotLogged"];
        };
    };
    confirmSumReview: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": {
                    version: number;
                    /**
                     * @description Ausdrückliche Bestätigung im Dialog mit den Folgen
                     * @constant
                     */
                    confirmed: true;
                    /** @description Vermerk, ohne Leerraum am Rand; mehrzeilig */
                    note: string;
                };
            };
        };
        responses: {
            /** @description Überprüfung festgehalten */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Mandate"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            409: components["responses"]["Conflict"];
            422: components["responses"]["Invalid"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    getZeroVersionOptions: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Möglichkeiten */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ZeroVersionOptions"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            409: components["responses"]["Conflict"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    setMandateToZero: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ZeroVersionInput"];
            };
        };
        responses: {
            /** @description Mandat mit Gesamtsumme 0,00 € ohne Positionen */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Mandate"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            409: components["responses"]["Conflict"];
            422: components["responses"]["Invalid"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    changePolicyholder: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["PolicyholderChangeInput"];
            };
        };
        responses: {
            /** @description Mandat mit dem neuen Versicherungsnehmer als Entwurf */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Mandate"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            409: components["responses"]["Conflict"];
            422: components["responses"]["Invalid"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    withdrawPolicyholderChange: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": {
                    version: number;
                    /**
                     * @description Ausdrückliche Bestätigung nach Nachfrage mit Folgen
                     * @constant
                     */
                    confirmed: true;
                };
            };
        };
        responses: {
            /** @description Mandat mit dem bisherigen Versicherungsnehmer */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Mandate"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            409: components["responses"]["Conflict"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    deleteErroneousMandate: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": {
                    version: number;
                    /**
                     * @description Ausdrückliche Bestätigung nach Nachfrage mit Folgen (FR-072)
                     * @constant
                     */
                    confirmed: true;
                };
            };
        };
        responses: {
            /** @description Gelöscht */
            204: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            409: components["responses"]["Conflict"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    recordObjection: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": {
                    version: number;
                    /**
                     * @description Ausdrückliche Bestätigung nach Nachfrage mit Folgen (FR-072)
                     * @constant
                     */
                    confirmed: true;
                    /**
                     * Format: date
                     * @description Frühester Eingang bei der Vertrauensperson oder der Geschäftsstelle; höchstens 14 Tage nach documentsHandedOverOn
                     */
                    receivedOn: string;
                };
            };
        };
        responses: {
            /** @description Widerspruch protokolliert und Mandat gelöscht */
            204: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            409: components["responses"]["Conflict"];
            422: components["responses"]["Invalid"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    createPosition: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": {
                    version: number;
                    position: components["schemas"]["PositionInput"];
                };
            };
        };
        responses: {
            /** @description Gespeichert; Mandat mit neuer Version */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Mandate"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            409: components["responses"]["Conflict"];
            422: components["responses"]["Invalid"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    updatePosition: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
                positionId: components["parameters"]["PositionId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": {
                    version: number;
                    position: components["schemas"]["PositionInput"];
                    /** @description Bestätigt das Entfernen der Fahrzeugangaben; sonst 422 CONFIRMATION_REQUIRED am Feld kind */
                    confirmDetailsRemoval?: boolean | null;
                };
            };
        };
        responses: {
            /** @description Gespeichert; ohne inhaltliche Änderung bleibt die Version gleich */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Mandate"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            409: components["responses"]["Conflict"];
            422: components["responses"]["Invalid"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    deletePosition: {
        parameters: {
            query: {
                /** @description Version des Mandats, auf der die Änderung beruht */
                version: components["parameters"]["Version"];
            };
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
                positionId: components["parameters"]["PositionId"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Entfernt; Mandat mit neuer Version */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Mandate"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            409: components["responses"]["Conflict"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    createBuilding: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": {
                    version: number;
                    building: components["schemas"]["BuildingInput"];
                };
            };
        };
        responses: {
            /** @description Gespeichert; Mandat mit neuer Version */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Mandate"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            409: components["responses"]["Conflict"];
            422: components["responses"]["Invalid"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    updateBuilding: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
                buildingId: components["schemas"]["RandomId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": {
                    version: number;
                    building: components["schemas"]["BuildingInput"];
                };
            };
        };
        responses: {
            /** @description Gespeichert; Mandat mit neuer Version */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Mandate"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            409: components["responses"]["Conflict"];
            422: components["responses"]["Invalid"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    deleteBuilding: {
        parameters: {
            query: {
                /** @description Version des Mandats, auf der die Änderung beruht */
                version: components["parameters"]["Version"];
                confirmContentsDeleted?: boolean;
            };
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
                buildingId: components["schemas"]["RandomId"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Entfernt; Mandat mit neuer Version */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Mandate"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            409: components["responses"]["Conflict"];
            422: components["responses"]["Invalid"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    reorderHousehold: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": {
                    version: number;
                    order: components["schemas"]["HouseholdOrderInput"];
                };
            };
        };
        responses: {
            /** @description Gespeichert; Mandat mit neuer Version */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Mandate"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            409: components["responses"]["Conflict"];
            422: components["responses"]["Invalid"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    createPositionGroup: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": {
                    version: number;
                    group: components["schemas"]["PositionGroupInput"];
                };
            };
        };
        responses: {
            /** @description Gespeichert; Mandat mit neuer Version */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Mandate"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            409: components["responses"]["Conflict"];
            422: components["responses"]["Invalid"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    updatePositionGroup: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
                groupId: components["schemas"]["RandomId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": {
                    version: number;
                    group: components["schemas"]["PositionGroupInput"];
                };
            };
        };
        responses: {
            /** @description Gespeichert; Mandat mit neuer Version */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Mandate"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            409: components["responses"]["Conflict"];
            422: components["responses"]["Invalid"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    deletePositionGroup: {
        parameters: {
            query: {
                /** @description Version des Mandats, auf der die Änderung beruht */
                version: components["parameters"]["Version"];
                confirmPositionsDeleted?: boolean;
            };
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
                groupId: components["schemas"]["RandomId"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Entfernt; Mandat mit neuer Version */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Mandate"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            409: components["responses"]["Conflict"];
            422: components["responses"]["Invalid"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    getPositionTemplateState: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
                positionId: components["parameters"]["PositionId"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Der Stand */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["PositionTemplateState"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    getPositionPhoto: {
        parameters: {
            query?: {
                size?: "FULL" | "THUMBNAIL";
            };
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
                positionId: components["parameters"]["PositionId"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Das Foto (höchstens 2.000 Pixel) oder das Vorschaubild (höchstens 320 Pixel) */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "image/jpeg": string;
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
        };
    };
    uploadPositionPhoto: {
        parameters: {
            query: {
                /** @description Version des Mandats, auf der die Änderung beruht */
                version: components["parameters"]["Version"];
            };
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
                positionId: components["parameters"]["PositionId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "image/jpeg": string;
                "image/png": string;
            };
        };
        responses: {
            /** @description Gespeichert; Mandat mit neuer Version */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Mandate"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            409: components["responses"]["Conflict"];
            /** @description Größer als 10 MB */
            413: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            /** @description Weder image/jpeg noch image/png */
            415: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            422: components["responses"]["Invalid"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    deletePositionPhoto: {
        parameters: {
            query: {
                /** @description Version des Mandats, auf der die Änderung beruht */
                version: components["parameters"]["Version"];
            };
            header?: never;
            path: {
                mandateId: components["parameters"]["MandateId"];
                positionId: components["parameters"]["PositionId"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Entfernt; Mandat mit neuer Version */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Mandate"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            409: components["responses"]["Conflict"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    getOrganisation: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Name, Kurzname und Kontakt für Fragen zum Zugang; nichts sonst */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["PublicOrganisation"];
                };
            };
            /** @description Noch keine Organisation angelegt */
            204: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
        };
    };
    getProgramLogo: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Das Logo */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "image/png": string;
                    "image/svg+xml": string;
                };
            };
            /** @description Unverändert (If-None-Match) */
            304: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            404: components["responses"]["NotFound"];
        };
    };
    getVatRates: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /**
             * @description Heute gültige Sätze in der Reihenfolge des Administrators; genau einer vorausgewählt
             *     (gilt die vorausgewählte Satzart heute nicht, der erste); leer, wenn heute keiner gilt
             */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["VatRates"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    getFaq: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Einträge in der Reihenfolge der Verwaltung; leer, wenn alle entfernt wurden */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Faq"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    getSumLimits: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Aktueller Höchstanteil */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["SumLimits"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    getSingleItemRules: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Fassung, deren Zeitraum heute (Europe/Berlin) enthält */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["SingleItemRules"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    getReferenceValues: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Aktueller Stand; leer, solange nichts übernommen ist */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ReferenceValues"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    listOwnProposals: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Die Vorschläge */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["OwnProposals"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    countUnseenProposals: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Die Zahl */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["UnseenProposalCount"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    markProposalsSeen: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Vermerkt */
            204: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    withdrawProposal: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID eines Vorschlags (048) */
                proposalId: components["parameters"]["ProposalId"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Zurückgezogen */
            204: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            /** @description PROPOSAL_DECIDED */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    getPositionTemplates: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Der ganze Katalog; leer, solange nichts angelegt ist */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["PositionTemplates"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    getBankDirectory: {
        parameters: {
            query?: never;
            header?: {
                "If-None-Match"?: string;
            };
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Verzeichnis */
            200: {
                headers: {
                    ETag?: string;
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BankDirectory"];
                };
            };
            /** @description Unverändert seit dem ETag aus If-None-Match */
            304: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    getBankDirectoryNotices: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description offene Hinweise */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["BankDirectoryNotices"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    reviewBankDirectoryNotices: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["BankDirectoryNoticeReview"];
            };
        };
        responses: {
            /** @description Bestätigt; dieser und ältere Hinweise entfallen für diesen Administrator */
            204: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            422: components["responses"]["Invalid"];
        };
    };
    getAdminOrganisation: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Angaben, Version, Anlage und letzte Änderung */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["AdminOrganisation"];
                };
            };
            /** @description Noch keine Organisation angelegt */
            204: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    changeOrganisation: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["OrganisationChange"];
            };
        };
        responses: {
            /** @description Geändert; Verlaufseintrag und Sicherheitsereignis ORGANISATION_CHANGED geschrieben */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["AdminOrganisation"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            /** @description REAUTHENTICATION_REQUIRED oder fehlende Rolle */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            404: components["responses"]["NotFound"];
            /** @description STALE_VERSION */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            422: components["responses"]["Invalid"];
        };
    };
    createOrganisation: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["OrganisationInput"];
            };
        };
        responses: {
            /** @description Angelegt; Verlaufseintrag und Sicherheitsereignis ORGANISATION_CREATED geschrieben */
            201: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["AdminOrganisation"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            /** @description REAUTHENTICATION_REQUIRED oder fehlende Rolle */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description ORGANISATION_EXISTS */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            422: components["responses"]["Invalid"];
        };
    };
    getOrganisationHistory: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Höchstens 100 Einträge; Einträge entfallen nach 731 Tagen (FR-016) */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["OrganisationHistoryEntry"][];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    getAdminVatRates: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Satzarten; Version 0 und ohne lastChangedAt, solange die gesetzlichen Vorgaben gelten */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["AdminVatRates"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    changeVatRates: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["VatRatesChange"];
            };
        };
        responses: {
            /** @description Gespeichert */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["AdminVatRates"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            /** @description REAUTHENTICATION_REQUIRED oder fehlende Rolle */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description STALE_VERSION */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            422: components["responses"]["Invalid"];
        };
    };
    getAdminSumLimits: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Version 0 und ohne lastChangedAt, solange die Vorgabe 15 % gilt */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["AdminSumLimits"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    changeSumLimits: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["SumLimitsChange"];
            };
        };
        responses: {
            /** @description Gespeichert */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["AdminSumLimits"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            /** @description REAUTHENTICATION_REQUIRED oder fehlende Rolle */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description STALE_VERSION */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            422: components["responses"]["Invalid"];
        };
    };
    getAdminLetterhead: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Version 0 und ohne lastChangedAt, solange die Voreinstellung gilt */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["AdminLetterhead"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    changeLetterhead: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["LetterheadChange"];
            };
        };
        responses: {
            /** @description Gespeichert */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["AdminLetterhead"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            /** @description REAUTHENTICATION_REQUIRED oder fehlende Rolle */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description STALE_VERSION */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            422: components["responses"]["Invalid"];
        };
    };
    sampleLetterheadDocument: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["LetterheadSample"];
            };
        };
        responses: {
            /** @description Probedokument als Anhang Probedokument-Versicherungsschein.pdf, Cache-Control no-store */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/pdf": string;
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            422: components["responses"]["Invalid"];
        };
    };
    getAdminLogos: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Logos (ohne Bild) und Höchstgröße */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["AdminLogos"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    getAdminLogoImage: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description Verwendung des Logos (022) */
                usage: components["parameters"]["LogoUsage"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Das Logo, Kopfzeilen wie getProgramLogo */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "image/png": string;
                    "image/svg+xml": string;
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
        };
    };
    saveLogo: {
        parameters: {
            query: {
                /** @description Version des Logos, auf der die Änderung beruht (0 vor dem ersten Speichern) */
                version: components["parameters"]["LogoVersion"];
            };
            header?: never;
            path: {
                /** @description Verwendung des Logos (022) */
                usage: components["parameters"]["LogoUsage"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "image/png": string;
                "image/svg+xml": string;
            };
        };
        responses: {
            /** @description Gespeichert */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["AdminLogos"];
                };
            };
            401: components["responses"]["Unauthorized"];
            /** @description REAUTHENTICATION_REQUIRED oder fehlende Rolle */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description STALE_VERSION oder ORGANISATION_MISSING */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Größer als 2.000.000 Byte */
            413: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            /** @description Weder image/png noch image/svg+xml */
            415: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            422: components["responses"]["Invalid"];
            429: components["responses"]["LimitExceeded"];
        };
    };
    removeLogo: {
        parameters: {
            query: {
                /** @description Version des Logos, auf der die Änderung beruht (0 vor dem ersten Speichern) */
                version: components["parameters"]["LogoVersion"];
            };
            header?: never;
            path: {
                /** @description Verwendung des Logos (022) */
                usage: components["parameters"]["LogoUsage"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Entfernt */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["AdminLogos"];
                };
            };
            401: components["responses"]["Unauthorized"];
            /** @description REAUTHENTICATION_REQUIRED oder fehlende Rolle */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description STALE_VERSION */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
        };
    };
    checkLogo: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description Verwendung des Logos (022) */
                usage: components["parameters"]["LogoUsage"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "image/png": string;
                "image/svg+xml": string;
            };
        };
        responses: {
            /** @description Gültig */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["LogoCheck"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            /** @description Größer als 2.000.000 Byte */
            413: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            /** @description Weder image/png noch image/svg+xml */
            415: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            422: components["responses"]["Invalid"];
            429: components["responses"]["LimitExceeded"];
        };
    };
    changeLogoSettings: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["LogoSettingsChange"];
            };
        };
        responses: {
            /** @description Gespeichert */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["AdminLogos"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            /** @description REAUTHENTICATION_REQUIRED oder fehlende Rolle */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description STALE_VERSION */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            422: components["responses"]["Invalid"];
            429: components["responses"]["LimitExceeded"];
        };
    };
    getLegacyImportSetting: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Version 0 und aus, solange kein Administrator den Schalter geändert hat */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["LegacyImportSetting"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    changeLegacyImportSetting: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["LegacyImportSettingChange"];
            };
        };
        responses: {
            /** @description Gespeichert */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["LegacyImportSetting"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            /** @description REAUTHENTICATION_REQUIRED oder fehlende Rolle */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description STALE_VERSION oder KEY_MISSING */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            422: components["responses"]["Invalid"];
        };
    };
    getAdminHandoverRules: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Version 0 und ohne lastChangedAt, solange die Voreinstellung von 20 Tagen gilt */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["AdminHandoverRules"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    changeHandoverRules: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["HandoverRulesChange"];
            };
        };
        responses: {
            /** @description Gespeichert */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["AdminHandoverRules"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            /** @description REAUTHENTICATION_REQUIRED oder fehlende Rolle */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description STALE_VERSION */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            422: components["responses"]["Invalid"];
        };
    };
    getAdminSumReviewRules: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Version 0 und ohne lastChangedAt, solange die Voreinstellung gilt (5 Jahre, 1 Jahr nach einer Überprüfung ohne Änderung, 20 %) */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["AdminSumReviewRules"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    changeSumReviewRules: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["SumReviewRulesChange"];
            };
        };
        responses: {
            /** @description Gespeichert */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["AdminSumReviewRules"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            /** @description REAUTHENTICATION_REQUIRED oder fehlende Rolle */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description STALE_VERSION */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            422: components["responses"]["Invalid"];
        };
    };
    getAdminAcquirerTerminationRules: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Version 0 und ohne lastChangedAt, solange die Voreinstellung von 1 Monat gilt */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["AdminAcquirerTerminationRules"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    changeAcquirerTerminationRules: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["AcquirerTerminationRulesChange"];
            };
        };
        responses: {
            /** @description Gespeichert */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["AdminAcquirerTerminationRules"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            /** @description REAUTHENTICATION_REQUIRED oder fehlende Rolle */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description STALE_VERSION */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            422: components["responses"]["Invalid"];
        };
    };
    getAdminFaq: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Version 0 und ohne lastChangedAt, solange die mitgelieferten Fragen gelten */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["AdminFaq"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    changeFaq: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["FaqChange"];
            };
        };
        responses: {
            /** @description Gespeichert */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["AdminFaq"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            /** @description REAUTHENTICATION_REQUIRED oder fehlende Rolle */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description STALE_VERSION */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            422: components["responses"]["Invalid"];
        };
    };
    getLicenceNumber: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description number ist null ohne Nummer; Version 0 und ohne lastChangedAt vor der ersten Änderung */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["LicenceNumber"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    changeLicenceNumber: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["LicenceNumberChange"];
            };
        };
        responses: {
            /** @description Gespeichert */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["LicenceNumber"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            /** @description REAUTHENTICATION_REQUIRED oder fehlende Rolle */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description STALE_VERSION */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            422: components["responses"]["Invalid"];
        };
    };
    getAnnexTexts: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Immer alle fünf Arten; current ist null, solange es keinen Text gibt */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["AnnexTexts"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    publishAnnexText: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                kind: components["schemas"]["AnnexKind"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["AnnexTextChange"];
            };
        };
        responses: {
            /** @description Stand der Anlage danach */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["AnnexTextState"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            /** @description REAUTHENTICATION_REQUIRED oder fehlende Rolle */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description STALE_VERSION */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            422: components["responses"]["Invalid"];
            429: components["responses"]["LimitExceeded"];
        };
    };
    getAnnexTextVersion: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                kind: components["schemas"]["AnnexKind"];
                number: number;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Die Fassung mit Text oder Blatt */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["AnnexText"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
        };
    };
    createAnnexSample: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                kind: components["schemas"]["AnnexKind"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["AnnexSample"];
            };
        };
        responses: {
            /** @description Probedokument als Anhang Probedokument-<Anlage>.pdf, Cache-Control no-store */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/pdf": string;
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            422: components["responses"]["Invalid"];
        };
    };
    getAdminSingleItemRules: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Version 0 und ohne lastChangedAt, solange die Voreinstellung ab 01.01.1900 gilt */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["AdminSingleItemRules"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    changeSingleItemRules: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["SingleItemRulesChange"];
            };
        };
        responses: {
            /** @description Gespeichert */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["AdminSingleItemRules"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            /** @description REAUTHENTICATION_REQUIRED oder fehlende Rolle */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description STALE_VERSION */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            422: components["responses"]["Invalid"];
        };
    };
    getAdminReferenceValues: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Aktueller Stand, Status beider Quellen, Verlauf (neueste zuerst) */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["AdminReferenceValues"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    reviewOrganisation: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["OrganisationReview"];
            };
        };
        responses: {
            /** @description Bestätigt; der Hinweis entfällt für diesen Administrator */
            204: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            /** @description STALE_VERSION, die Angaben wurden inzwischen erneut geändert */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            422: components["responses"]["Invalid"];
        };
    };
    listAbsenceTransfers: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Personen und Übergaben */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["AbsenceTransfers"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["ReadNotLogged"];
        };
    };
    offerAbsenceTransfer: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["AbsenceTransferOffer"];
            };
        };
        responses: {
            /** @description Das offene Angebot */
            201: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["AbsenceTransfer"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            /** @description REAUTHENTICATION_REQUIRED, wenn die Anmeldung mit beiden Faktoren länger als 5 Minuten zurückliegt; sonst fehlt Rolle oder Faktor */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Mindestens ein Mandat gehört nicht der Person oder ist nicht verfügbar */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description PERSON_NOT_LOCKED oder ALREADY_OFFERED */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Feldfehler wie bei offerTransfer, dazu from (REQUIRED) */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["ReadNotLogged"];
        };
    };
    listAbsenceTransferCandidates: {
        parameters: {
            query: {
                /** @description Die gesperrte Person */
                from: string;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Die Auswahl */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["TransferCandidates"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            /** @description PERSON_NOT_LOCKED */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["ReadNotLogged"];
        };
    };
    withdrawAbsenceTransfer: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID einer Übergabe von Mandaten (049) */
                transferId: components["parameters"]["TransferId"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Die Übergabe mit ihrem neuen Stand */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["AbsenceTransfer"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            /** @description TRANSFER_CLOSED, wenn schon entschieden ist */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["ReadNotLogged"];
        };
    };
    listOfficeNotices: {
        parameters: {
            query?: {
                status?: "OPEN" | "DONE";
                /** @description Seite ab 0; liegt sie hinter dem Ende, die letzte vorhandene */
                page?: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Seite der Meldungen */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["OfficeNoticePage"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            /** @description Feldfehler: page (OUT_OF_RANGE) */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["ReadNotLogged"];
        };
    };
    countOfficeNotices: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Die Zahl */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["OfficeNoticeCount"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    getOfficeNotice: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID einer Meldung an die Geschäftsstelle (046) */
                noticeId: components["parameters"]["NoticeId"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Die Meldung */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["OfficeNoticeDetails"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["ReadNotLogged"];
        };
    };
    completeOfficeNotice: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID einer Meldung an die Geschäftsstelle (046) */
                noticeId: components["parameters"]["NoticeId"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Stand der Meldung */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["OfficeNoticeProgress"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            /** @description NOTICE_UNREAD: noch nicht geöffnet oder neue Antwort */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["ReadNotLogged"];
        };
    };
    reopenOfficeNotice: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID einer Meldung an die Geschäftsstelle (046) */
                noticeId: components["parameters"]["NoticeId"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Stand der Meldung */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["OfficeNoticeProgress"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["ReadNotLogged"];
        };
    };
    askOfficeQuery: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID einer Meldung an die Geschäftsstelle (046) */
                noticeId: components["parameters"]["NoticeId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["QueryText"];
            };
        };
        responses: {
            /** @description Stand der Meldung mit offener Rückfrage */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["OfficeNoticeProgress"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            /** @description NOTICE_UNREAD, NOTICE_DONE, QUERY_OPEN, TOO_MANY_QUERIES (20 je Meldung) oder MANDATE_NOT_AVAILABLE */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Feldfehler: text (REQUIRED, LENGTH, INVALID_CHARACTERS) */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["ReadNotLogged"];
        };
    };
    getOfficeCertificate: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID einer Meldung an die Geschäftsstelle (046) */
                noticeId: components["parameters"]["NoticeId"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Das PDF */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/pdf": string;
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            /** @description Meldung unbekannt, ohne Version oder Dokument, oder Mandat nicht mehr verfügbar */
            404: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description DOCUMENT_DAMAGED */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["ReadNotLogged"];
        };
    };
    getOfficeSignedCertificate: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID einer Meldung an die Geschäftsstelle (046) */
                noticeId: components["parameters"]["NoticeId"];
                /** @description Kennung aus OfficeNoticeDetails.signedCertificates */
                documentId: string;
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Die Datei */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/pdf": string;
                    "image/jpeg": string;
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["ReadNotLogged"];
        };
    };
    checkCertificate: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["CertificateCheckRequest"];
            };
        };
        responses: {
            /** @description Ergebnis */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["CertificateCheck"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            /** @description CHECK_NOT_POSSIBLE: Die Version lässt sich derzeit nicht lesen */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Feldfehler: code (INVALID_FORMAT) */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["ReadNotLogged"];
        };
    };
    checkLegacyCertificate: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["LegacyCertificateCheckRequest"];
            };
        };
        responses: {
            /** @description Ergebnis */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["LegacyCertificateCheck"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            /** @description LEGACY_CHECK_UNAVAILABLE: Das Geheimnis des Altsystems ist nicht hinterlegt */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Feldfehler: totalSum, positionCount (OUT_OF_RANGE), code (INVALID_FORMAT) */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["ReadNotLogged"];
        };
    };
    listExports: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description eigene Exporte, neueste zuerst; nie Passwort oder Inhalte */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Export"][];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    requestExport: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ExportRequest"];
            };
        };
        responses: {
            /** @description angenommen */
            202: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ExportAccepted"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            /** @description REAUTHENTICATION_REQUIRED, FULL_EXPORT_DISABLED oder fehlende Rolle */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description EXPORT_RUNNING (ein Export läuft bereits in der Instanz) */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description VALIDATION_FAILED, PURPOSE_NOT_CONFIRMED */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    getExportOptions: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description ob der Vollexport vom Betreiber freigegeben ist */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ExportOptions"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    listExportTrustedPersons: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Konten mit der Rolle Vertrauensperson, nach Benutzerkennung sortiert */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ExportTrustedPerson"][];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    getExport: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                exportId: components["parameters"]["ExportId"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Status, Kontrollsummen und Prüfwert */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["Export"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
        };
    };
    downloadExport: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                exportId: components["parameters"]["ExportId"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description ZIP-Archiv, AES-256 (WinZip-AES) */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/zip": string;
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    getContribution: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Auswahl */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ContributionOverview"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    previewContribution: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ContributionChoice"];
            };
        };
        responses: {
            /** @description Vorschau */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ContributionPreview"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            /**
             * @description NO_CREDITOR, CREDITOR_NOT_CHECKED, NO_PREMIUM_RATE, NO_REDUCTION_CUTOFF (027 FR-007),
             *     FORMAT_VERSION_NOT_ALLOWED, DUE_DATE_NOT_ALLOWED; jeweils CONTRIBUTION_REJECTED
             */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            422: components["responses"]["Invalid"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    createContributionFile: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ContributionChoice"];
            };
        };
        responses: {
            /** @description pain.008-Datei; Kopfzeile X-Vera-Checksum mit dem SHA-256 */
            200: {
                headers: {
                    "X-Vera-Checksum"?: string;
                    [name: string]: unknown;
                };
                content: {
                    "application/xml": string;
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            /** @description REAUTHENTICATION_REQUIRED oder fehlende Rolle */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /**
             * @description wie bei der Vorschau, dazu REPEAT_NOT_CONFIRMED (es gibt eine Datei für ein Wirtschaftsjahr,
             *     das sich mit dem gewählten überschneidet), PREVIEW_OUTDATED (Anzahl oder Summe weicht von expected ab) und NO_DEBITS (kein Mandat
             *     mit Lastschrift)
             */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            422: components["responses"]["Invalid"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    reviewCreditor: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["CreditorReview"];
            };
        };
        responses: {
            /** @description Bestätigt */
            204: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            /** @description STALE_VERSION, die Gläubigerdaten wurden inzwischen erneut geändert */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            422: components["responses"]["Invalid"];
        };
    };
    getContributionSettings: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Einstellungen; Version 0 und ohne Gläubiger, solange nichts gespeichert ist */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ContributionSettings"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    changeContributionSettings: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ContributionSettingsChange"];
            };
        };
        responses: {
            /** @description Gespeichert */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ContributionSettings"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            /** @description REAUTHENTICATION_REQUIRED oder fehlende Rolle */
            403: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /**
             * @description STALE_VERSION; CUTOFF_CHANGE_NOT_CONFIRMED (027 FR-023): Für das laufende oder vorige
             *     Wirtschaftsjahr gibt es schon eine Datei, und die Änderung verschiebt oder entfernt
             *     dessen Stichtag oder ändert das Wirtschaftsjahr. Nichts wird gespeichert; mit
             *     confirmCollectedYears true erneut senden.
             */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            422: components["responses"]["Invalid"];
        };
    };
    getContributionHistory: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Höchstens 100 Einträge; IBAN nur maskiert */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ContributionHistoryEntry"][];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    reviewCreditorAsAdministrator: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["CreditorReview"];
            };
        };
        responses: {
            /** @description Bestätigt */
            204: {
                headers: {
                    [name: string]: unknown;
                };
                content?: never;
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            /** @description STALE_VERSION */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            422: components["responses"]["Invalid"];
        };
    };
    listQuestions: {
        parameters: {
            query?: {
                /** @description Seite ab 0; liegt sie hinter dem Ende, die letzte vorhandene */
                page?: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Seite der eigenen Fragen */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["QuestionPage"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            /** @description Feldfehler: page (OUT_OF_RANGE) */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    askQuestion: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["QuestionInput"];
            };
        };
        responses: {
            /** @description Die Frage */
            201: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["QuestionDetails"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            /** @description Feldfehler: subject, text (REQUIRED, LENGTH, INVALID_CHARACTERS), mandateId (NOT_ALLOWED) */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["ReadNotLogged"];
        };
    };
    countUnreadQuestions: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Die Zahl */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["UnreadQuestionCount"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    getQuestion: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID einer Frage an die Geschäftsstelle (050) */
                questionId: components["parameters"]["QuestionId"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Die Frage */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["QuestionDetails"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    replyToQuestion: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID einer Frage an die Geschäftsstelle (050) */
                questionId: components["parameters"]["QuestionId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["QuestionEntryInput"];
            };
        };
        responses: {
            /** @description Die Frage mit dem neuen Beitrag */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["QuestionDetails"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            /** @description QUESTION_CLOSED, QUESTION_CHANGED (inzwischen ein weiterer Beitrag) oder TOO_MANY_ENTRIES (50 je Frage) */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Feldfehler: text (REQUIRED, LENGTH, INVALID_CHARACTERS), seenEntries (REQUIRED, OUT_OF_RANGE) */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["ReadNotLogged"];
        };
    };
    closeQuestion: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID einer Frage an die Geschäftsstelle (050) */
                questionId: components["parameters"]["QuestionId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["QuestionClosingInput"];
            };
        };
        responses: {
            /** @description Die abgeschlossene Frage */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["QuestionDetails"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            /** @description QUESTION_CLOSED, QUESTION_CHANGED (inzwischen ein weiterer Beitrag) */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Feldfehler: seenEntries (REQUIRED, OUT_OF_RANGE) */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["ReadNotLogged"];
        };
    };
    listOfficeQuestions: {
        parameters: {
            query?: {
                status?: components["schemas"]["QuestionStatus"];
                /** @description Seite ab 0; liegt sie hinter dem Ende, die letzte vorhandene */
                page?: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Seite der Fragen */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["OfficeQuestionPage"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            /** @description Feldfehler: page (OUT_OF_RANGE) */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["ReadNotLogged"];
        };
    };
    countWaitingQuestions: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Die Zahl */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["WaitingQuestionCount"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    getOfficeQuestion: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID einer Frage an die Geschäftsstelle (050) */
                questionId: components["parameters"]["QuestionId"];
            };
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Die Frage */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["OfficeQuestionDetails"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["ReadNotLogged"];
        };
    };
    answerQuestion: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID einer Frage an die Geschäftsstelle (050) */
                questionId: components["parameters"]["QuestionId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["QuestionEntryInput"];
            };
        };
        responses: {
            /** @description Die Frage mit der Antwort */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["OfficeQuestionDetails"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            /** @description QUESTION_CLOSED, QUESTION_CHANGED (inzwischen ein weiterer Beitrag) oder TOO_MANY_ENTRIES (50 je Frage) */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Feldfehler: text (REQUIRED, LENGTH, INVALID_CHARACTERS), seenEntries (REQUIRED, OUT_OF_RANGE) */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["ReadNotLogged"];
        };
    };
    closeOfficeQuestion: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID einer Frage an die Geschäftsstelle (050) */
                questionId: components["parameters"]["QuestionId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["QuestionClosingInput"];
            };
        };
        responses: {
            /** @description Die abgeschlossene Frage */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["OfficeQuestionDetails"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            /** @description QUESTION_CLOSED, QUESTION_CHANGED (inzwischen ein weiterer Beitrag) oder QUESTION_UNANSWERED (noch keine Antwort) */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            /** @description Feldfehler: seenEntries (REQUIRED, OUT_OF_RANGE) */
            422: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["ReadNotLogged"];
        };
    };
    listProposals: {
        parameters: {
            query: {
                status: "OPEN" | "DECIDED";
                page?: number;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Eine Seite */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["ProposalPage"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            422: components["responses"]["Invalid"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    countOpenProposals: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Die Zahl */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["OpenProposalCount"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    listAssignableTemplates: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Die Vorlagen */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["PositionTemplates"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    acceptProposal: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID eines Vorschlags (048) */
                proposalId: components["parameters"]["ProposalId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["PositionTemplateInput"];
            };
        };
        responses: {
            /** @description Entschieden */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["OfficeProposal"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            /** @description PROPOSAL_DECIDED */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            422: components["responses"]["Invalid"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    mergeProposal: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID eines Vorschlags (048) */
                proposalId: components["parameters"]["ProposalId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ProposalMerge"];
            };
        };
        responses: {
            /** @description Entschieden */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["OfficeProposal"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            /** @description PROPOSAL_DECIDED */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            422: components["responses"]["Invalid"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    rejectProposal: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID eines Vorschlags (048) */
                proposalId: components["parameters"]["ProposalId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["ProposalRejection"];
            };
        };
        responses: {
            /** @description Entschieden */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["OfficeProposal"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            /** @description PROPOSAL_DECIDED */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            422: components["responses"]["Invalid"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    evaluateOtherPositions: {
        parameters: {
            query?: {
                /** @description true: zugeordnete Positionen mit Vorlage */
                assigned?: boolean;
            };
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Die Auswertung */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["OtherPositions"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    assignOtherPositions: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["OtherPositionsAssignment"];
            };
        };
        responses: {
            /** @description Zugeordnet */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["OtherPositionsAssigned"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            /** @description NO_FREE_POSITIONS (eine Zeile hat keine freie Position mehr; nichts zugeordnet) */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            422: components["responses"]["Invalid"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    removeAssignments: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["AssignmentRemoval"];
            };
        };
        responses: {
            /** @description Aufgehoben */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["AssignmentsRemoved"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            /** @description NO_ASSIGNED_POSITIONS */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            422: components["responses"]["Invalid"];
            429: components["responses"]["LimitExceeded"];
            503: components["responses"]["RestoreInProgress"];
        };
    };
    getAdminPositionTemplates: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Der ganze Katalog, zurückgezogene Vorlagen eingeschlossen */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["AdminPositionTemplates"];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
    createPositionTemplate: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["PositionTemplateInput"];
            };
        };
        responses: {
            /** @description Angelegt */
            201: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["AdminPositionTemplate"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            422: components["responses"]["Invalid"];
            429: components["responses"]["LimitExceeded"];
        };
    };
    changePositionTemplate: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID einer Positionsvorlage (037) */
                templateId: components["parameters"]["TemplateId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["PositionTemplateChange"];
            };
        };
        responses: {
            /** @description Gespeichert */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["AdminPositionTemplate"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            /** @description STALE_VERSION oder NOT_ACTIVE (zurückgezogen, zuerst wieder aufnehmen) */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            422: components["responses"]["Invalid"];
            429: components["responses"]["LimitExceeded"];
        };
    };
    withdrawPositionTemplate: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID einer Positionsvorlage (037) */
                templateId: components["parameters"]["TemplateId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["PositionTemplateVersion"];
            };
        };
        responses: {
            /** @description Gespeichert */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["AdminPositionTemplate"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            /** @description STALE_VERSION */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            422: components["responses"]["Invalid"];
            429: components["responses"]["LimitExceeded"];
        };
    };
    restorePositionTemplate: {
        parameters: {
            query?: never;
            header?: never;
            path: {
                /** @description ID einer Positionsvorlage (037) */
                templateId: components["parameters"]["TemplateId"];
            };
            cookie?: never;
        };
        requestBody: {
            content: {
                "application/json": components["schemas"]["PositionTemplateVersion"];
            };
        };
        responses: {
            /** @description Gespeichert */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["AdminPositionTemplate"];
                };
            };
            400: components["responses"]["BadRequest"];
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            404: components["responses"]["NotFound"];
            /** @description STALE_VERSION */
            409: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/problem+json": components["schemas"]["Problem"];
                };
            };
            422: components["responses"]["Invalid"];
            429: components["responses"]["LimitExceeded"];
        };
    };
    adoptLegacyPositionTemplates: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Zahl der neuen Vorlagen */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": {
                        added: number;
                    };
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
            422: components["responses"]["Invalid"];
            429: components["responses"]["LimitExceeded"];
        };
    };
    getPositionTemplateHistory: {
        parameters: {
            query?: never;
            header?: never;
            path?: never;
            cookie?: never;
        };
        requestBody?: never;
        responses: {
            /** @description Höchstens 100 Einträge */
            200: {
                headers: {
                    [name: string]: unknown;
                };
                content: {
                    "application/json": components["schemas"]["PositionTemplateHistoryEntry"][];
                };
            };
            401: components["responses"]["Unauthorized"];
            403: components["responses"]["Forbidden"];
        };
    };
}
type WithRequired<T, K extends keyof T> = T & {
    [P in K]-?: T[P];
};
