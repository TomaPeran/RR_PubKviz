import Icon from './Icon.jsx'

export default function Brand({ className = '' }) {
  return (
    <div className={`brand ${className}`}>
      <span className="brand__logo">
        <Icon name="pint" size={16} />
      </span>
      <span className="brand__name">
        Pint<span>&amp;</span>Quiz
      </span>
    </div>
  )
}
