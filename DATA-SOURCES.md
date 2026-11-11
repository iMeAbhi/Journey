# Map, city search and sample imagery

## Geography

- `app/src/main/assets/land.json`: simplified polygon outer rings derived from Natural Earth's 1:110m countries GeoJSON, public domain. Source: https://github.com/nvkelso/natural-earth-vector/blob/master/geojson/ne_110m_admin_0_countries.geojson. Terms: https://www.naturalearthdata.com/about/terms-of-use/.
- `app/src/main/assets/cities.json`: 34,208 city records derived from GeoNames cities15000, with country and administrative-region names from countryInfo and admin1CodesASCII. Downloaded for this build on 10 November 2026; source files are daily updated. GeoNames is licensed under Creative Commons Attribution 4.0: https://www.geonames.org/about.html and https://download.geonames.org/export/dump/.

Map boundaries are a general overview at low resolution, not a navigation or boundary-authority product. Route lines connect recorded stops, not actual road/rail tracks. City lookup and mapping use bundled data without an API key or device-location access.

## Fictional destination photography

These images were generated with the built-in `image_gen` tool. They are not user photos. Only explicitly loaded dummy journeys receive sample covers and journal photos. The map/theme backdrop can use the sample coast image.

Saved project assets:

- `app/src/main/assets/kerala.jpg`
- `app/src/main/assets/jaipur.jpg`
- `app/src/main/assets/hills.jpg`
- `app/src/main/assets/coast.jpg` (reused generated coastal sample from the Days project)

Final generation prompts:

**Kerala:** Photorealistic travel photograph for a travel journal app hero, landscape 3:2 composition. A traditional Kerala houseboat moored on calm backwaters at golden hour, palm-lined banks, warm reflected light on green-blue water, documentary travel photography with natural atmosphere and fine realistic detail, boat comfortably positioned in center-right, lower quarter dark enough for white interface title overlay later. Premium but natural, peaceful slow travel. No people close up, no text, no logos, no watermark, no UI. This is a fictional sample destination photograph, not a user's photo.

**Jaipur:** Photorealistic travel photograph to bundle as fictional sample imagery in a travel journal app. Landscape 3:2. Jaipur Hawa Mahal ornate pink sandstone facade in warm soft morning light, street level travel photography, intricate architectural texture, cropped visually beautiful facade and a little pale sky, authentic pink city atmosphere, no foreground identifiable people, no text, logos, watermark or interface. Natural restrained coral and warm cream colors, editorial travel photography.

**Himalayas:** Photorealistic landscape 3:2 travel photograph for fictional sample imagery in a travel journal app. Broad Himalayan valley in Himachal Pradesh with distant layered snow capped mountains, green cedar and pine slopes, a small cluster of traditional hillside houses at right, warm clear late spring afternoon, fresh air and authentic quiet mountain travel feeling, restrained natural photographic colors, no identifiable people, no lettering or branding, no interface, no watermark. Compose for a beautiful horizontal crop.

**Coast:** Create one photorealistic vertical 2:3 coastal photograph for the full-screen wallpaper of a calm, premium personal journal app. A quiet Goa beach at dawn: top two thirds pale open blue sky with delicate soft clouds and lots of low-detail negative space, lower third turquoise sea, pale sand, a few palms at far right edge. No people, no buildings, no text, no UI or watermark. Naturally soft hazy photographic depth, subdued blue and warm cream palette, peaceful and airy, suitable behind translucent readable glass UI. No dramatic high contrast.
