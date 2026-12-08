import { useState } from 'react'
import { Link, useNavigate } from 'react-router-dom'
import { motion } from 'framer-motion'
import { useAuth } from '../contexts/AuthContext'
import { useToast } from '../contexts/ToastContext'
import Logo from '../components/Logo'
import { departments, recentAcademicYears } from '../constants/registrationOptions'

export default function Register() {
  const [name,setName]=useState(''); const [email,setEmail]=useState(''); const [department,setDepartment]=useState(''); const [rollNumber,setRollNumber]=useState(''); const [academicYear,setAcademicYear]=useState(''); const [password,setPassword]=useState(''); const [confirm,setConfirm]=useState(''); const [loading,setLoading]=useState(false)
  const {register}=useAuth(); const {addToast}=useToast(); const navigate=useNavigate()
  const submit=async (event)=>{event.preventDefault();if(password!==confirm)return addToast('Passwords do not match','error');if(password.length<10)return addToast('Password must be at least 10 characters','error');setLoading(true);const result=await register(name,email,password,department,rollNumber,academicYear);setLoading(false);if(!result.success)return addToast(result.error,'error');addToast('Account created. Your group assignment was sent to your faculty guide for approval.','success');navigate('/student/dashboard')}
  return <div className="min-h-screen bg-gradient-to-br from-[#101B49] via-[#315BDB] to-[#7547E8] flex items-center justify-center p-4"><motion.div initial={{opacity:0,y:10}} animate={{opacity:1,y:0}} className="w-full max-w-md bg-white rounded-3xl shadow-2xl p-8 sm:p-10">
    <Link to="/"><Logo/></Link><h1 className="text-2xl font-extrabold text-[#172554] mt-8">Create a student account</h1><p className="text-sm text-gray-500 mt-1 mb-6">Enter your official roll number and academic year. Your assigned guide will verify your account request, even if your name is written differently in the allocation.</p>
    <form onSubmit={submit} className="space-y-3"><label className="block text-sm font-medium">Full name<input required maxLength="255" value={name} onChange={e=>setName(e.target.value)} className="input-field mt-1" autoComplete="name"/></label>
      <label className="block text-sm font-medium">Email<input required type="email" maxLength="320" value={email} onChange={e=>setEmail(e.target.value)} className="input-field mt-1" autoComplete="email"/></label>
      <label className="block text-sm font-medium">Roll number<input required maxLength="50" value={rollNumber} onChange={e=>setRollNumber(e.target.value)} className="input-field mt-1" placeholder="BECO2627C099" autoCapitalize="characters"/></label>
      <label className="block text-sm font-medium">Academic year<select required value={academicYear} onChange={e=>setAcademicYear(e.target.value)} className="input-field mt-1"><option value="">Select academic year</option>{recentAcademicYears.map(year => <option key={year} value={year}>{year}</option>)}</select></label>
      <label className="block text-sm font-medium">Department <span className="font-normal text-gray-400">(optional)</span><select value={department} onChange={e=>setDepartment(e.target.value)} className="input-field mt-1"><option value="">Select department</option>{departments.map(option => <option key={option} value={option}>{option}</option>)}</select></label>
      <label className="block text-sm font-medium">Password<input required minLength="10" maxLength="128" type="password" value={password} onChange={e=>setPassword(e.target.value)} className="input-field mt-1" autoComplete="new-password"/><span className="text-xs text-gray-400">At least 10 characters</span></label>
      <label className="block text-sm font-medium">Confirm password<input required type="password" value={confirm} onChange={e=>setConfirm(e.target.value)} className="input-field mt-1" autoComplete="new-password"/></label>
      <button disabled={loading} className="btn-primary w-full text-sm disabled:opacity-60">{loading?'Creating account…':'Create Account'}</button>
    </form><p className="text-center text-sm text-gray-500 mt-5">Faculty member? <Link to="/register/faculty" className="font-semibold text-blue-600">Create Faculty Account</Link></p><p className="text-center text-sm text-gray-500 mt-2">Already registered? <Link to="/login" className="font-semibold text-blue-600">Sign in</Link></p>
  </motion.div></div>
}
