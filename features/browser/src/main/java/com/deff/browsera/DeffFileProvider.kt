package com.deff.browsera

import androidx.core.content.FileProvider

/**
 * App-owned FileProvider. A distinct subclass prevents Android manifest merger
 * from treating it as Downpour's own FileProvider declaration (same base class).
 */
class DeffFileProvider : FileProvider()
