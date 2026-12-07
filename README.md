# Random Episode for CloudStream

A [CloudStream](https://github.com/recloudstream/cloudstream) plugin that adds two buttons to every series page:

- **Random (this season)** plays a random episode from the season you're looking at.
- **Random (all)** plays a random episode from any season of the show.

Works on phones, tablets and Android TV. Playback goes through the same path as tapping an episode, so watch progress, Resume and sync plugins all work normally.

## Install

In CloudStream, go to **Settings → Extensions → Add repository** and enter:

```
https://raw.githubusercontent.com/ahandro1/cloudstream-random-episode-plugin/main/repo.json
```

Then install **RandomEpisode** from the repository's plugin list.

This repository also lists my [CloudSync](https://github.com/ahandro1/cloudsync-plugin) plugin, and CloudSync's repository lists this one, so either URL gives you both.

## Where the buttons go

| Layout | Placement |
| --- | --- |
| Phone / tablet | A row of two buttons above the Season and Sort buttons |
| TV, "Action row" (default) | Two round buttons right after Resume |
| TV, "Episodes panel" | Two items under the season list in the Episodes panel |

Pick the TV placement from the plugin's settings button in **Settings → Extensions**. The change applies the next time you open a show.

## How it works

CloudStream has no plugin API for its show page, so this plugin:

1. Listens for fragment lifecycle events on the app's activity and spots the show page (`ResultFragmentPhone` / `ResultFragmentTv`) when its view is created.
2. Gets the page's `ResultViewModel2` through `ViewModelProvider`, the same instance the page uses.
3. Reads the full episode map and the current season from the view model's private `currentEpisodes` and `currentIndex` fields by reflection. CloudStream release builds aren't minified, so these names are stable. The page itself only exposes 50 episodes at a time.
4. Adds the buttons next to the app's own views, copying their style. On TV it rewires the remote's focus links so D-pad navigation reaches them.
5. On click, picks an episode (never the same one twice in a row) and sends the app's own "play episode" event.

Everything is wrapped in try/catch. If a CloudStream update renames something, the buttons disappear instead of crashing the app.

## Limitations

- Autoplay after a random episode continues with the next episode in order, not another random one.
- "This season" means the season currently selected on the page.
- Because it relies on CloudStream internals, a CloudStream update can break it until the plugin is updated.

## Building

Push to `main` and GitHub Actions builds the `.cs3` and publishes it to the `builds` branch. To build locally you need the Android SDK:

```
./gradlew RandomEpisode:make
```

## License

GPL-3.0
