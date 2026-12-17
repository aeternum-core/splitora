import React from 'react';
import { getInitials } from '../utils/format';

export const Avatar: React.FC<{
  name: string;
  color?: string;
  size?: 'sm' | 'md' | 'lg';
}> = ({ name, color = '#0F766E', size = 'md' }) => {
  const dims =
    size === 'sm' ? 'h-7 w-7 text-xs' : size === 'lg' ? 'h-12 w-12 text-base' : 'h-9 w-9 text-xs';

  return (
    <div
      className={`${dims} inline-flex shrink-0 items-center justify-center rounded-full font-semibold text-white shadow-sm`}
      style={{ backgroundColor: color || '#0F766E' }}
    >
      {getInitials(name)}
    </div>
  );
};
