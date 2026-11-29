# DKU Online · Gesture Prototype

## Run locally
Extract the ZIP. On Windows, double-click **Open DKU Online.cmd** (requires Node.js installed), or run **node server.mjs** from the extracted **app/** folder and open http://127.0.0.1:4173/. On macOS/Linux use the same Node command. No package install, CDN, account, or API key is needed.

## Routes
- **Desktop browser entry `/`** and **Mobile entry `/mobile.html`**: the daylight view of the modeled South Gate Tower with four entry directions. Swipe or drag **left for Social, right for Camp Market, up for DKU World, or down for Profile & tools**. The Social link at the right edge opens Space. The four arrow keys open the corresponding destinations. Scroll the desktop scene or use chapter buttons on either layout to preview the campus landmarks. On a narrow touchscreen, opening `/` selects the mobile layout automatically. Use `/?view=desktop` to force the wide-browser version.
- The **Social** page at `/social.html` has a connected, curved tab bar that changes from indigo in Space to ocean blue in Posts. Space opens the orbital chat directory. Posts opens the two-column campus feed with a central + for composing. A right swipe on open sky or the Campus home link returns to South Gate.
- **Profile & tools `/profile.html`**: edit a local display name, bio, and interests; manage joined activities; and find shortcuts to World, Forum, and Social.
- **DKU World `/world.html`**: a 2D overhead map and an optional on-demand WebGL orbit preview. Swipe down on the 2D map or use the Profile link. To avoid intercepting 3D orbit gestures, the canvas does not trigger navigation. The entry uses pre-rendered views of this same campus model, so opening the app does not require WebGL or the GLB. The teammate can replace `world.html` at the same URL, or mount their world into `#world-mount`. The current preview is not a finished world.
- **Camp Market `/forum/`**: uses the submitted DKU Campus Market HTML as the forum view, with its original labels, form, and structure. The upload did not include its linked CSS, JavaScript, or hero image, so those are supplied here. Demo listings are labeled. Search, category and availability filters, listing detail, and local create/edit/sold/delete are included. This prototype does not sync across browsers or publish student data.

The project intentionally does not deploy publicly. The local server binds to the loopback address; for testing on a physical mobile device use your team's development host.

## Asset provenance and checks
Three.js and the GLB loader are pinned to r180 and vendored under MIT; see `vendor/THREE-LICENSE.txt`. The entry scenes do not need the GLB to load. The model and map in Campus World are at `assets/dku-campus.glb` and `assets/campus-map.jpg`.

Four-direction entry routing, World-to-Profile, local Social and Profile interactions, and original Forum search were tested in Chromium at 390×844 touch and 1440×900 desktop. The Windows shortcut was not run in this environment.

## Detail and landscape update
The world model includes the cumulative architecture passes and the upgraded campus canopy. The app bundles a Meshopt-compressed GLB and its decoder, and loads them only after you choose **3D preview**. An eye-level view of Academic Avenue is available in the campus stops. Its lawn, bordering granite walks, Library and Community Center façades, and tree rows are modeled. The model includes 2,066 upgraded trees with 42 shared canopy meshes; 2,054 placements are GPU-instanced. There are 24 authored facade texture maps in eight finish families, and geometry refinements across 28 building groups and four ancillary structures. See Campus Reference Review for the photo-confidence notes and any approximate façades.

Open **review/index.html** in the extracted package or visit **http://127.0.0.1:4173/review/** for isolated views of each named building or major structure and the source-confidence audit. The detailed campus pass retains the original model's footprints.



## Steel Tower, Anime Lawn, and Paving
The South Gate Tower keeps its silhouette but now uses satin brushed stainless, with panel seams, arch lining and steel base fittings. The Blender source packs the brushed metal image maps. The web preview adds a procedural sky reflection without fetching external assets.

The Academic Avenue lawn and planting near the South Gate use the actual Homeward grass meshes `Grass_C_Detail` and `Grass_E_Detail`, with the `T_Grass_002_D` texture and the original 0.35 alpha cutoff. The browser version uses the two instanced meshes and does not run the original Unity shader or wind animation. Project asset reuse is for this private prototype; redistribution terms were not checked.

The South Gate forecourt, campus streets, and Academic Avenue granite walks use authored color, normal and roughness image maps, not just shader colors. Existing forecourt markings and pavement shapes are preserved. The home screen images are renders of the updated Blender scene.

## South Gate fabrication details
The tower shell and height are unchanged. A new pass adds machined arch trim, flush fasteners and individually laid granite plinth blocks. The South Gate reflecting pool, raised stainless world map and campus marker were modeled using DKU’s Phase 2 photographs and admissions photo as visual reference. The exact pool dimensions, sign, and fabrication hardware are approximations, not a survey. Made with Natural Earth, public-domain 1:110m geographic data: https://www.naturalearthdata.com/about/terms-of-use/.

The same Homeward grass is now 6.8–10.3 cm tall across all of the Academic Avenue grass panel, in 8,712 jittered, even placements. South Gate grass is unchanged. The close blades are instanced in the web version and hidden in the high aerial view.

## Social

Swipe left from South Gate to enter Space. Project stars travel slowly across the upper sky. Club and private-circle planets stay still when their joined chats fit on the visible arc. A crowded orbit rotates slowly and has previous and next buttons. Drag that orbit to follow your finger, flick for a short glide, or touch it again to take control. On very small screens, an orbit with no room for even one planet offers a chat picker. The fixed Friends water planet opens the bubble view.

Tap a planet or project star to bring it to the center and fly into its chat. Back reverses the flight. The sun at the lower right opens DKU Official, where you can find official channels, clubs, circle invitations, and projects. Joining a group adds its planet, and joining a project adds its star. With reduced motion enabled, the sky stays still until you move an orbit, and destinations open immediately.

Switch to Posts to browse campus photos and notes from individuals and circles. The centre + opens the composer. Select an author, add a title, story, and optional image, then publish. Posts and photos are saved to IndexedDB on this browser. Membership, likes, and chat history also stay on this device. The six feed photographs are cropped from the repository's campus images.

The original room and Friends interface lives at `/rooms.html`. Existing Social links from Profile still open the activity room, inbox, and People ocean.

People is one underwater field of 100 fictional friends. Tap the magnifier and type to filter. Close or Escape restores the field. Tap a portrait to open its profile, choose **Message** to enter a DM, then use **← People** to return. Close friends float near the surface and have customizable shell styles. The newest unread sender rises above the other bubbles. Earlier senders keep their badges until their DMs are opened.

To try incoming messages, open `/social.html?tab=people&demo=1` and click **Simulate DM** twice. In the full ocean the first two senders are Alex and Lin. The normal route has no simulation control. Reduced-motion mode retains sizes and unread badges with motion disabled.
