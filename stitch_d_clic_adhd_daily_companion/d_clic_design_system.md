---
name: "Déclic — Design System"
description: "Ultra-calm, neuro-friendly Material Design 3 system for Déclic, an ADHD daily companion app built on warm off-white surfaces, sage green focus accents, and Lexend typography."
---

## Overview

Déclic is a French-language ADHD daily companion app designed to reduce cognitive friction and decision fatigue. The interface prioritizes **neuro-friendly minimalism**: generous whitespace, soft warm off-white grounds, pure white cards with whisper-thin borders, and a calm sage-and-terracotta palette. Every screen avoids red urgency badges, harsh drop shadows, and visual clutter, guiding attention to one priority at a time.

## Colors

The palette pairs a grounding **Sage Green** primary (`#4A7C59`) for focus actions with a warm **Terracotta** accent (`#D97757`) for gentle time and energy cues, resting on a warm off-white canvas (`#F8F7F4`) and pure white cards (`#FFFFFF`).

- **Surface & Grounds:** `#F8F7F4` (`surface`) provides a low-glare reading canvas, while `#FFFFFF` (`surface-container`) elevates task cards with a subtle `#E6E4DD` (`outline-variant`) border.
- **Primary (Sage Green):** `#4A7C59` (`primary`) anchors the primary "Lancer Focus" CTA, active navigation pill, and focused task border.
- **Accent (Terracotta):** `#D97757` (`terracotta`) marks the current time indicator on the day progress strip without creating alarm.
- **Text Hierarchy:** `#1F2421` (`on-surface`) delivers crisp, comfortable contrast without harsh pure black, paired with `#5A605C` (`on-surface-variant`) for calm subtitles and durations.

```yaml
colors:
  terracotta: "#D97757"
  terracotta-container: "#FFEDE8"
  on-terracotta-container: "#7A2F15"
  slate-blue: "#5B7C99"
  slate-blue-container: "#EDF2F6"
  on-slate-blue-container: "#263B4D"
  light:
    primary: "#4A7C59"
    on-primary: "#FFFFFF"
    primary-container: "#EBF3E9"
    on-primary-container: "#1E5031"
    surface: "#F8F7F4"
    on-surface: "#1F2421"
    surface-container-low: "#F1EFEA"
    surface-container: "#FFFFFF"
    on-surface-variant: "#5A605C"
    outline: "#8D928E"
    outline-variant: "#E6E4DD"
```

## Typography

**Lexend** is used across all headline, title, body, and label roles. Designed specifically to improve reading fluency and reduce visual crowding, its open counters and generous x-height keep French task titles and time estimates effortless to scan.

```yaml
typography:
  headline-lg:
    fontFamily: "Lexend"
    fontSize: 36px
    fontWeight: 600
    lineHeight: 44px
    letterSpacing: -0.5px
  headline-lg-mobile:
    fontFamily: "Lexend"
    fontSize: 26px
    fontWeight: 600
    lineHeight: 34px
    letterSpacing: -0.25px
  headline-md:
    fontFamily: "Lexend"
    fontSize: 20px
    fontWeight: 600
    lineHeight: 28px
    letterSpacing: -0.15px
  title-lg:
    fontFamily: "Lexend"
    fontSize: 18px
    fontWeight: 600
    lineHeight: 26px
    letterSpacing: 0px
  title-md:
    fontFamily: "Lexend"
    fontSize: 16px
    fontWeight: 500
    lineHeight: 24px
    letterSpacing: 0px
  body-lg:
    fontFamily: "Lexend"
    fontSize: 16px
    fontWeight: 400
    lineHeight: 24px
    letterSpacing: 0px
  body-md:
    fontFamily: "Lexend"
    fontSize: 14px
    fontWeight: 400
    lineHeight: 20px
    letterSpacing: 0px
  label-lg:
    fontFamily: "Lexend"
    fontSize: 14px
    fontWeight: 500
    lineHeight: 20px
    letterSpacing: 0.1px
  label-md:
    fontFamily: "Lexend"
    fontSize: 12px
    fontWeight: 500
    lineHeight: 16px
    letterSpacing: 0.2px
  label-sm:
    fontFamily: "Lexend"
    fontSize: 12px
    fontWeight: 500
    lineHeight: 14px
    letterSpacing: 0.2px
```

## Layout & Spacing

A single-column **Fluid Grid** tailored for mobile (`390px` viewport) with `20px` horizontal page margins and a strict `4px` / `8px` spacing scale. Vertical rhythm is generous (`16px`–`24px` between sections) so no card feels cramped, and bottom content leaves clear breathing room above the fixed Material Design 3 navigation bar and floating action button.

```yaml
spacing:
  gutter-xs: 4px
  gutter-sm: 8px
  gutter-md: 12px
  gutter-lg: 16px
  gutter-xl: 20px
  section: 24px
  page-margin: 20px
```

## Elevation & Depth

Déclic uses **Low-contrast outlines** and **tonal layering** instead of drop shadows. Pure white cards (`#FFFFFF`) sit cleanly on the warm off-white background (`#F8F7F4`), separated by a `1px` `#E6E4DD` border. The active Focus Card uses a subtle sage green border (`#4A7C59` at soft weight or `1.5px`) to draw calm focus without heavy elevation. No harsh shadows are used anywhere in the system.

## Shapes

Soft, approachable Material Design 3 geometry: `24px` (`xl`) corner radius on all primary cards, `16px` (`md`) on the squircle FAB and medium containers, and `9999px` (`full`) on pills, buttons, circular checkboxes, and the active navigation indicator.

```yaml
rounded:
  sm: 8px
  DEFAULT: 12px
  md: 16px
  lg: 20px
  xl: 24px
  2xl: 28px
  full: 9999px
```

## Motion & Micro-interaction

Motion is unhurried, predictable, and gentle. Interactive taps respond softly within `150ms` using `ease-out` curves, while container transitions decelerate smoothly over `250ms`. Nothing bounces, pulses aggressively, or loops purely for decoration, and `prefers-reduced-motion` is respected.

```yaml
motion:
  state-change:
    duration: 150ms
    delay: 0ms
    timingFunction: ease-out
  surface-enter:
    duration: 250ms
    delay: 0ms
    timingFunction: cubic-bezier(0.2, 0, 0, 1)
  surface-exit:
    duration: 180ms
    delay: 0ms
    timingFunction: cubic-bezier(0.3, 0, 1, 1)
```

## Voice & Content Strategy

- **Tone of voice:** Warm, encouraging, and guilt-free in French (*tutoiement* naturel, e.g., "Bonjour Alex", "Une seule chose à la fois", "Je bloque").
- **Capitalisation:** Sentence case across all headings, task titles, pills, and buttons.
- **Action labels:** Clear, low-pressure verbs ("Lancer Focus", "Je bloque", "+ Idée").
- **Numbers & time:** French 24h format (`14h30`) and concise duration chips (`10 min`, `5 min`, `15 min`) with `tabular-nums`.

## Components

Component implementations live as individual HTML sticker sheet files in
`components/`. Each file contains the canonical, styled HTML components with
`<!-- COMPONENT: name -->` comment markers. Read each file before use.

- **Badge** → `@components/badge.html` — `badge-numeric`, `badge-dot`
- **Button** → `@components/button.html` — `button-primary`, `button-icon`, `button-with-icon`
- **Card** → `@components/card.html` — `card-elevated`, `card-action`, `card-interactive`, `card-interactive-2`
- **Typography** → `@components/typography.html` — `typography-display`, `typography-body`, `typography-label`

## Do's and Don'ts

- **Do** keep generous whitespace around the active Focus Card so it remains the undisputed focal point.
- **Do** use `#FFFFFF` cards with `24px` radius (`rounded-xl`) and `1px` `#E6E4DD` (`border-light-outline-variant`) borders.
- **Don't** use red badges, overdue warnings, exclamation marks, or harsh drop shadows.
- **Don't** crowd cards with secondary metadata, due dates, or nested sub-tasks on the main view.
