# omonomon: notes for agents

This is the Android app of Omon Omon. **It also has a website and an iOS version.** **When you change something here, do not forget to make the same change there.**

| Folder | What it is | Repo |
|---|---|---|
| `../omon-omon` | website (the Omon Omon pages and the Cloudflare Workers) | https://github.com/hifebriansyah/omonomon |
| `../omonomon-ios` | iOS app (Swift, SwiftUI) | https://github.com/hifebriansyah/omonomon-ios |

- Nothing is shared by code: each project has its own copy, so every change has to be made by hand in each one.
- Keep the same in all three: the Workers' API (`worker/api.js` and `worker/gemini.js` in the website project), the rules of the bond, the quests, the
  streak, the badges and the shop, what is saved and how, the texts, the ghosts and the colours.
- The ghosts, their stories, the texts and the pictures are copied from the website: change them there, then run `python3 tools/sync_data.py` here.
- `privacy.json` is the apps' own text, the same file in both apps.
- **The apps have no games for now.** A change to the games concerns the website only. The apps also leave out the ads, the 3D scenes, push
  notifications and the Google sign-in.
- A change that only concerns this platform (a build setting, a platform bug) stays here. Say so when you finish.
- If you cannot change or test another version now, tell the user which one is behind and what is missing.
- Each project is its own git repo: commit in each one, and keep each `README.md` current.
