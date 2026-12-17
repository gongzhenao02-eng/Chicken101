# Cozy Knitwear jump review

[Download the corrected GLB](cozy-knitwear-animated.glb). The standalone asset includes ten animation clips. The correction is baked into jump takeoff, fall, and soft landing and eases off as the character returns to a standing pose.

The skirt panels and covered knee mesh now move clear of one another in the reviewed poses. The original leg and foot animation tracks are preserved. A browser comparison of 125 poses found identical leg-joint and sampled shoe positions before and after the edit.

The visual pass included front and side views of takeoff, rise, apex, landing, and recovery. The eight-angle diagnostic pass reduced enclosed skin-colored mask hits from 15,013 to 160 across 1,000 views. The largest remaining diagnostic trace was nine pixels in a 240-by-250-pixel frame. There were no browser errors during the review. [QA data](qa.json)

This package is for standalone asset review.

![Before-and-after jump and landing poses with front and side lower-body checks](cozy-knitwear-jump-qa.jpg)

