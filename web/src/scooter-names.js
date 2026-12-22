// scooter-names.js — GET/PUT endpoints fuer den vom User vergebenen
// Anzeigename eines Scooters. Damit synct das Smartphone den Namen auf
// den Server und ein neues Geraet kann ihn nach erstem Connect wieder
// abholen — ohne Re-Tippen.
//
// Auth-Modell: der Endpoint akzeptiert sowohl INGEST_TOKEN (was das
// Smartphone fuers Streaming hat) als auch VIEW_TOKEN (was das Dashboard
// nutzt). Ist kein INGEST_TOKEN gesetzt, ist der Endpoint offen (single-user
// Default wie bei /ws/ingest).

import express, { Router } from 'express';
import { getScooterName, upsertScooterName } from './db.js';
import { checkAnyToken } from './auth.js';

export const scooterNames = Router();

function requireAnyToken(req, res, next) {
  if (checkAnyToken(req)) return next();
  res.status(401).json({ error: 'token_required' });
}

// Body-Parser nur lokal mounten — der Rest der App benutzt aktuell kein
// JSON-Body, also halten wir es ge-scoped. Erst nach dem Token-Check, damit
// ohne Token kein Body gelesen wird.
scooterNames.use(requireAnyToken, express.json({ limit: '4kb' }));

function isValidAddress(addr) {
  return typeof addr === 'string' && addr.trim().length > 0 && addr.length <= 64;
}

function isValidName(name) {
  return typeof name === 'string' && name.trim().length > 0 && name.length <= 128;
}

scooterNames.get('/', (req, res) => {
  const address = (req.query.address ?? '').toString().trim();
  if (!isValidAddress(address)) {
    res.status(400).json({ error: 'address_required' });
    return;
  }
  const row = getScooterName(address);
  if (!row) {
    res.status(404).json({ error: 'not_found' });
    return;
  }
  res.json(row);
});

scooterNames.put('/', (req, res) => {
  const body = req.body ?? {};
  const address = typeof body.address === 'string' ? body.address.trim() : '';
  const nameRaw = typeof body.name === 'string' ? body.name : '';
  const name = nameRaw.trim();
  if (!isValidAddress(address)) {
    res.status(400).json({ error: 'address_required' });
    return;
  }
  if (!isValidName(name)) {
    res.status(400).json({ error: 'name_required' });
    return;
  }
  const saved = upsertScooterName(address, name, Date.now());
  res.json(saved);
});
