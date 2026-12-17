import React from 'react';

export const BrandLogo: React.FC<{ showTagline?: boolean; size?: 'sm' | 'md' | 'lg' }> = ({
  showTagline = false,
  size = 'md',
}) => {
  const iconSize = size === 'sm' ? 'h-8 w-8' : size === 'lg' ? 'h-11 w-11' : 'h-9 w-9';
  const titleSize = size === 'sm' ? 'text-lg' : size === 'lg' ? 'text-2xl' : 'text-xl';

  return (
    <div className="flex items-center gap-2.5 select-none">
      <div
        className={`${iconSize} flex items-center justify-center rounded-xl bg-brand-700 text-white shadow-sm ring-1 ring-brand-800/20`}
      >
        <svg viewBox="0 0 32 32" fill="none" className="h-5 w-5" aria-hidden="true">
          <path
            d="M8 10.5C8 8.567 9.567 7 11.5 7H22.5C23.328 7 24 7.672 24 8.5C24 9.328 23.328 10 22.5 10H11.5C11.224 10 11 10.224 11 10.5C11 10.776 11.224 11 11.5 11H19.5C21.985 11 24 13.015 24 15.5C24 17.985 21.985 20 19.5 20H16"
            stroke="currentColor"
            strokeWidth="2.4"
            strokeLinecap="round"
          />
          <path
            d="M24 21.5C24 23.433 22.433 25 20.5 25H9.5C8.672 25 8 24.328 8 23.5C8 22.672 8.672 22 9.5 22H20.5C20.776 22 21 21.776 21 21.5C21 21.224 20.776 21 20.5 21H12.5C10.015 21 8 18.985 8 16.5C8 14.015 10.015 12 12.5 12H16"
            stroke="#5EEAD4"
            strokeWidth="2.4"
            strokeLinecap="round"
          />
        </svg>
      </div>
      <div className="flex flex-col leading-tight">
        <span className={`${titleSize} font-display font-bold tracking-tight text-slate-900 dark:text-white`}>
          Splitora
        </span>
        {showTagline && (
          <span className="text-[11px] font-medium tracking-wide text-slate-500 dark:text-slate-400">
            Spend Together. Settle Smarter.
          </span>
        )}
      </div>
    </div>
  );
};
