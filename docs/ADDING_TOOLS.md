# How to Add New AI Tools

All AI tools live in `app/src/main/assets/ai_tools.json`. Future catalog updates only require editing this JSON array (or hosting an updated copy at an HTTPS URL configured inside **Settings → JSON URL**).

## Entry Schema

```json
{
  "id": "example-ai",
  "name": "Example AI",
  "category": "Chat AI",
  "description": "Concise 1-2 sentence overview.",
  "website": "https://example.com",
  "free": true,
  "pricing": "FREEMIUM",
  "logo": "https://www.google.com/s2/favicons?domain=example.com&sz=128",
  "rating": 4.7,
  "featured": false,
  "trending": false,
  "isNew": true,
  "previewGroup": "chat",
  "features": [
    "Key capability 1",
    "Key capability 2"
  ],
  "tags": ["assistant", "free"]
}
```

Supported categories: `Chat AI`, `Image Generator`, `Video Generator`, `Coding AI`, `Writing AI`, `Productivity AI`, `Education AI`, `Marketing AI`, `Voice AI`, `Music AI`.

Supported `previewGroup` values: `chat`, `visual`, `code`.
