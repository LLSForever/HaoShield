# Websites in browsers

Settings > Websites in browsers rests chosen sites in the phone's browsers, the way blocked apps rest.

## How it works

The blocking service already watches which app is on screen. When that app is a known browser, it
also reads the browser's address bar (by the bar's view id, or failing that, the one text field
outside the page) and takes the site's host from it. Nothing it reads is stored or leaves the phone;
only today's minutes on listed sites and any running passes are kept, on this phone only.

A listed site (and its subdomains) rests:

- during protected time;
- during set hours, on the days chosen, even without a session (a window may run past midnight);
- once the daily allowance is spent, until the day turns;
- when Soft block social media is on, if the site is still on the social list, even with no
  session and even if Rest websites is off. A live session still decides first.

A rested site gets the usual boundary, with its own wording. A written note opens it for fifteen
minutes, as it does for an app, with or without a session; the note goes in the journal.

The presets are groups (social, video) rather than a fixed list, so anyone can make the list their
own. The list is kept as the person left it; presets only fill it until it is first edited.

## Why not a DNS or VPN filter

Android allows only one VPN at a time, Private DNS and Chrome's Secure DNS go around a local DNS
filter, and a blocked lookup shows the browser's own error page rather than the boundary. Reading
the address bar needs only the accessibility service the app already has.

## Limits

- Browsers it doesn't know may slip past; the list lives in `BrowserAddressReader`.
- Links opened inside other apps' own web views aren't read.
- The allowance is written down every 30 seconds, so it can run a little over.
- Google Play asks apps that read screen content through accessibility to say so plainly in the
  app and in the store declaration; the service description says it reads the address bar.
