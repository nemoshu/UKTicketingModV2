---
id: concept-overview
title: What this is
part: understanding
order: 10
---

This mod recreates the behaviour of a real-world pay-as-you-go transit ticketing
system inside Minecraft. You travel by touching a card at barriers and readers;
the system charges the right fare, keeps a running total, applies daily and
weekly limits, and lets you check what you have spent.

Nautilus Card is the mod's in-game travel card. This is an independent simulation,
not affiliated with transport operators; payments are simulated.

## The four kinds of user

- **A passenger** just wants to know what a journey costs. The public
  [fare finder](#surface-fare-finder) answers that without any sign-in.
- **A customer** holds a card and an account. Through the web you can
  [top up](#surface-customer-card), read your journey history, and manage
  Travelcards.
- **A player in the world** carries the card as an item and touches it at
  barriers, validators, and the [ticket machine](#surface-inworld-pom).
- **An administrator** configures the system — stations, fares, devices, and
  accounts — through the back-office.

## Where things happen

Most passenger and customer activity happens on the **web**, in an ordinary
browser. Travelling itself happens **in the world**, at the blocks that read
your card. Administration happens on the **web back-office**, behind a sign-in.

## What the rest of this guide covers

Part 1 (these pages) explains **how the system behaves** — how fares, caps,
Travelcards, journeys, and devices work, so you can make sense of what you see.
Part 2 explains **how to operate each surface**, step by step.
