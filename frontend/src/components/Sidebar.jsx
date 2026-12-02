import { NavLink } from 'react-router-dom';
import BrandMark from './BrandMark';

export default function Sidebar({ navItems = [] }) {
  return (
    <aside className="lf-sidebar" aria-label="Main navigation">
      <div className="lf-sidebar-brand"><BrandMark light /></div>
      <nav className="lf-nav-list">
        {navItems.map((item) => (
          <NavLink
            key={item.to}
            to={item.to}
            className={({ isActive }) => `lf-nav-link${isActive ? ' active' : ''}`}
          >
            {item.label}
          </NavLink>
        ))}
      </nav>
    </aside>
  );
}
