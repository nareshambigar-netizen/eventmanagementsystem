export default function SkeletonLoader({ cards = 3 }: { cards?: number }) {
  return <div className="dashboard-skeleton" aria-label="Loading dashboard" role="status"><span className="sr-only">Loading your dashboard</span><div className="skeleton-banner"><i/><div><i/><i/></div></div><div className="skeleton-metrics">{Array.from({ length: cards }, (_, index) => <div className="skeleton-metric" key={index}><i/><i/><i/></div>)}</div><div className="skeleton-list">{Array.from({ length: 3 }, (_, index) => <div className="skeleton-row" key={index}><i/><div><i/><i/></div><i/></div>)}</div></div>;
}
