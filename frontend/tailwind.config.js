/** @type {import('tailwindcss').Config} */
export default {
  content: [
    "./index.html",
    "./src/**/*.{js,ts,jsx,tsx}",
  ],
  theme: {
    extend: {
      colors: {
        indigo: {
          50: '#F5F6FF',
          100: '#EEF1FF',
          200: '#DCE3FF',
          300: '#BFCBFF',
          400: '#8DA2F8',
          500: '#5E7BE9',
          600: '#315BDB',
          700: '#4338CA',
          800: '#172554',
          900: '#101B49',
          950: '#0B1335',
        },
        navy: {
          50: '#F5F6FF',
          100: '#e0e7ff',
          200: '#c7d2fe',
          300: '#a5b4fc',
          400: '#818cf8',
          500: '#6366f1',
          600: '#315BDB',
          700: '#4338CA',
          800: '#172554',
          900: '#101B49',
          950: '#0B1335',
        },
        accent: {
          blue: '#315BDB',
          purple: '#7547E8',
          indigo: '#4338CA',
        }
      },
      fontFamily: {
        sans: ['Inter', 'system-ui', '-apple-system', 'sans-serif'],
      },
      backgroundImage: {
        'gradient-radial': 'radial-gradient(var(--tw-gradient-stops))',
        'hero-gradient': 'linear-gradient(135deg, #315BDB 0%, #7547E8 100%)',
        'card-gradient': 'linear-gradient(135deg, #ffffff 0%, #F5F6FF 100%)',
      },
      animation: {
        'float': 'float 6s ease-in-out infinite',
        'pulse-slow': 'pulse 4s cubic-bezier(0.4, 0, 0.6, 1) infinite',
      },
      keyframes: {
        float: {
          '0%, 100%': { transform: 'translateY(0px)' },
          '50%': { transform: 'translateY(-20px)' },
        }
      }
    },
  },
  plugins: [],
}
