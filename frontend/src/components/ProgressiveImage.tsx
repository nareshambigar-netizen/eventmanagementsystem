import { useState } from 'react';
import { resolveCachedImageUrl } from '../api/eventSphereApi';

export default function ProgressiveImage({
  src,
  alt = '',
  className = '',
  eager = false,
  style,
}: {
  src?: string | null;
  alt?: string;
  className?: string;
  eager?: boolean;
  style?: React.CSSProperties;
}) {
  const [loaded, setLoaded] = useState(false);
  const [fallbackRaw, setFallbackRaw] = useState(false);
  const [failed, setFailed] = useState(false);

  if (!src || failed) return null;

  const resolvedSrc = fallbackRaw ? src : resolveCachedImageUrl(src);

  return (
    <div className="progressive-image-wrap" style={style}>
      {!loaded && <div className="progressive-image-skeleton" aria-hidden="true" />}
      <img
        className={`${className} progressive-image ${loaded ? 'is-loaded' : ''}`}
        src={resolvedSrc}
        alt={alt}
        loading={eager ? 'eager' : 'lazy'}
        fetchPriority={eager ? 'high' : 'auto'}
        decoding="async"
        onLoad={() => setLoaded(true)}
        onError={() => {
          if (!fallbackRaw && resolvedSrc !== src) {
            setFallbackRaw(true);
          } else {
            setFailed(true);
            setLoaded(true);
          }
        }}
      />
    </div>
  );
}
