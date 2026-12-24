import logo from '../../../../assets/app/logo.svg';

interface DodoLogoProps {
  size?: number;
}

export function DodoLogo({ size = 28 }: DodoLogoProps) {
  return <img src={logo} width={size} height={size} alt="" />;
}
